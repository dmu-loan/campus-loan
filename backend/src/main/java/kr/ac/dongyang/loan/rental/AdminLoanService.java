package kr.ac.dongyang.loan.rental;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.borrower.LatePenaltyService;
import kr.ac.dongyang.loan.borrower.RestrictionAction;
import kr.ac.dongyang.loan.borrower.RestrictionHistory;
import kr.ac.dongyang.loan.borrower.RestrictionHistoryRepository;
import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.notification.SmsService;
import kr.ac.dongyang.loan.notification.SmsType;
import kr.ac.dongyang.loan.rental.dto.LateFixRequest;
import kr.ac.dongyang.loan.rental.dto.LoanResponse;
import kr.ac.dongyang.loan.rental.dto.SettlementRequest;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 대여 목록·상세·반납·반환·지각 정정 */
@Service
public class AdminLoanService {

  private static final String NOT_FOUND = "없는 대여입니다.";
  private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);
  private static final LocalDate LATEST = LocalDate.of(9999, 12, 30);

  private final Clock clock;
  private final LoanRepository loans;
  private final BorrowerRepository borrowers;
  private final RestrictionHistoryRepository histories;
  private final AdminAccountRepository accounts;
  private final LatePenaltyService penalty;
  private final SmsService sms;
  private final AuditService audit;

  public AdminLoanService(
      Clock clock,
      LoanRepository loans,
      BorrowerRepository borrowers,
      RestrictionHistoryRepository histories,
      AdminAccountRepository accounts,
      LatePenaltyService penalty,
      SmsService sms,
      AuditService audit) {
    this.clock = clock;
    this.loans = loans;
    this.borrowers = borrowers;
    this.histories = histories;
    this.accounts = accounts;
    this.penalty = penalty;
    this.sms = sms;
    this.audit = audit;
  }

  /**
   * 대여 목록. 승인일(from~to, 양쪽 포함)로 DB에서 거른 뒤 상태·지각·검색어는 메모리에서 거릅니다.
   *
   * <p>상태는 지금 시각으로 계산하는 값이라 DB 조건으로 쓰기 어렵고, 학생회 규모에서는 대여 건수가 많지 않습니다.
   */
  @Transactional(readOnly = true)
  public List<LoanResponse> list(
      LoanStatus status, Boolean late, String q, LocalDate from, LocalDate to) {
    LocalDate start = from == null ? EARLIEST : from;
    LocalDate end = to == null ? LATEST : to;
    if (end.isBefore(start)) {
      throw ApiException.badRequest("조회 기간의 끝 날짜가 시작 날짜보다 빠릅니다.");
    }
    LocalDateTime now = now();
    Predicate<Loan> filter = loan -> true;
    if (status != null) {
      filter = filter.and(loan -> loan.status(now) == status);
    }
    if (Boolean.TRUE.equals(late)) {
      filter = filter.and(Loan::isLate);
    }
    String keyword = q == null ? "" : q.strip().toLowerCase(Locale.ROOT);
    if (!keyword.isEmpty()) {
      filter = filter.and(loan -> matches(loan, keyword));
    }
    return loans.findIssuedBetween(start.atStartOfDay(), end.plusDays(1).atStartOfDay()).stream()
        .filter(filter)
        .map(loan -> LoanResponse.of(loan, now))
        .toList();
  }

  @Transactional(readOnly = true)
  public LoanResponse detail(Long id) {
    Loan loan = loans.findById(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    return LoanResponse.of(loan, now());
  }

  /** 반납. 고유번호를 대여 가능으로 돌리고, 기한이 지났으면 연체 1회를 더합니다. */
  @Transactional
  public LoanResponse giveBack(Long id, SettlementRequest body, AdminPrincipal admin) {
    LocalDateTime now = now();
    Loan loan = lockWithBorrower(id);
    if (loan.isReturned()) {
      throw ApiException.conflict("이미 반납된 대여입니다.");
    }
    loan.getUnits().forEach(Unit::giveBack);
    boolean late = loan.markReturned(now, body.deposit(), body.card());
    if (late) {
      penalty.addLate(studentNo(loan));
    }
    sms.queue(loan, SmsType.RETURNED);
    audit.record(admin, AuditAction.LOAN_RETURN, "대여 #" + id + " 반납" + (late ? " (지각)" : ""));
    return LoanResponse.of(loan, now);
  }

  /** 반납 뒤 남은 보증금·학생증 반환 */
  @Transactional
  public LoanResponse settle(Long id, SettlementRequest body, AdminPrincipal admin) {
    Loan loan = lock(id);
    if (!loan.isReturned()) {
      throw ApiException.conflict("반납 전인 대여입니다. 먼저 반납 처리해 주세요.");
    }
    loan.settle(body.deposit(), body.card());
    audit.record(
        admin, AuditAction.LOAN_SETTLE, "대여 #" + id + " 반환" + (loan.isSettled() ? " 완료" : " (일부)"));
    return LoanResponse.of(loan, now());
  }

  /** 지각 판정 정정. 연체 횟수를 1 늘리거나 줄이고, 이용 제한 이력에 LATE_FIX로 남깁니다. */
  @Transactional
  public LoanResponse fixLate(Long id, LateFixRequest body, AdminPrincipal admin) {
    Loan loan = lockWithBorrower(id);
    if (!loan.isReturned()) {
      throw ApiException.conflict("반납 전인 대여는 지각 판정을 바꿀 수 없습니다.");
    }
    boolean late = body.late();
    if (loan.isLate() == late) {
      throw ApiException.conflict(late ? "이미 지각으로 기록되어 있습니다." : "이미 정상 반납으로 기록되어 있습니다.");
    }
    String studentNo = studentNo(loan);
    String reason = body.reason().strip();
    loan.changeLate(late);
    // 이력은 정정 → (3회가 되면) 자동 제한 순서로 남습니다.
    Borrower borrower = borrowers.findForUpdate(studentNo).orElseThrow();
    histories.save(
        new RestrictionHistory(
            borrower,
            RestrictionAction.LATE_FIX,
            reason,
            accounts.getReferenceById(admin.accountId())));
    if (late) {
      penalty.addLate(studentNo);
    } else {
      penalty.removeLate(studentNo);
    }
    audit.record(
        admin,
        AuditAction.LOAN_LATE_FIX,
        "대여 #" + id + " 지각 정정: " + (late ? "지각" : "정상") + " (" + reason + ")");
    return LoanResponse.of(loan, now());
  }

  private Loan lock(Long id) {
    return loans.findForUpdate(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
  }

  /**
   * 연체 횟수를 바꿀 수 있는 작업은 학번 → 대여 순서로 잠급니다.
   *
   * <p>학생 신청 접수(학번 → 대여·신청)와 순서가 같아야, 같은 학번이 신청하는 순간 반납·정정해도 서로 기다리다 교착에 빠지지 않습니다.
   */
  private Loan lockWithBorrower(Long id) {
    String studentNo =
        loans.findStudentNoById(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    borrowers.findForUpdate(studentNo).orElseThrow();
    return lock(id);
  }

  private static String studentNo(Loan loan) {
    return loan.getRequest().getBorrower().getStudentNo();
  }

  /** 이름·학번·고유번호 검색 */
  private static boolean matches(Loan loan, String keyword) {
    RentalRequest r = loan.getRequest();
    return r.getName().toLowerCase(Locale.ROOT).contains(keyword)
        || r.getBorrower().getStudentNo().contains(keyword)
        || loan.getUnits().stream()
            .anyMatch(u -> u.getCode().toLowerCase(Locale.ROOT).contains(keyword));
  }

  private LocalDateTime now() {
    return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
  }
}
