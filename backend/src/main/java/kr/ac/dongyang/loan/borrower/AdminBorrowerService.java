package kr.ac.dongyang.loan.borrower;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.dongyang.loan.borrower.dto.BorrowerDetailResponse;
import kr.ac.dongyang.loan.borrower.dto.BorrowerDetailResponse.LoanHistory;
import kr.ac.dongyang.loan.borrower.dto.BorrowerDetailResponse.SuspensionHistory;
import kr.ac.dongyang.loan.borrower.dto.BorrowerResponse;
import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 학생 목록·이력·이용 제한·연체 횟수 변경 */
@Service
public class AdminBorrowerService {

  private static final String NOT_FOUND = "신청 기록이 없는 학번입니다.";

  private final Clock clock;
  private final BorrowerRepository borrowers;
  private final RestrictionHistoryRepository histories;
  private final RentalRequestRepository requests;
  private final LoanRepository loans;
  private final AdminAccountRepository accounts;
  private final AuditService audit;

  public AdminBorrowerService(
      Clock clock,
      BorrowerRepository borrowers,
      RestrictionHistoryRepository histories,
      RentalRequestRepository requests,
      LoanRepository loans,
      AdminAccountRepository accounts,
      AuditService audit) {
    this.clock = clock;
    this.borrowers = borrowers;
    this.histories = histories;
    this.requests = requests;
    this.loans = loans;
    this.accounts = accounts;
    this.audit = audit;
  }

  /** 학번 순. q는 이름·학번 일부, suspended가 true면 제한된 학생만 */
  @Transactional(readOnly = true)
  public List<BorrowerResponse> list(String q, Boolean suspended) {
    Map<String, String> names = latestNames();
    String keyword = q == null ? "" : q.strip();
    return borrowers.findAll().stream()
        .filter(b -> !Boolean.TRUE.equals(suspended) || b.isSuspended())
        .map(b -> BorrowerResponse.of(b, names.get(b.getStudentNo())))
        .filter(
            b ->
                keyword.isEmpty()
                    || b.studentNo().contains(keyword)
                    || (b.name() != null && b.name().contains(keyword)))
        .sorted(Comparator.comparing(BorrowerResponse::studentNo))
        .toList();
  }

  @Transactional(readOnly = true)
  public BorrowerDetailResponse detail(String studentNo) {
    Borrower borrower = find(studentNo);
    LocalDateTime now = LocalDateTime.now(clock);
    List<LoanHistory> loanHistory =
        loans.findByStudentNo(studentNo).stream().map(loan -> toHistory(loan, now)).toList();
    List<SuspensionHistory> restrictionHistory =
        histories.findByBorrowerStudentNoOrderByIdDesc(studentNo).stream()
            .map(
                h ->
                    new SuspensionHistory(
                        h.getCreatedAt(),
                        h.getAction(),
                        h.getReason(),
                        h.getActor() == null ? null : AuditService.actorName(h.getActor())))
            .toList();
    return new BorrowerDetailResponse(
        studentNo,
        latestNames().get(studentNo),
        borrower.getLateCount(),
        borrower.isSuspended(),
        loanHistory,
        restrictionHistory);
  }

  /** 이용 제한·해제. 이미 같은 상태면 409 */
  @Transactional
  public BorrowerResponse changeSuspension(
      String studentNo, boolean suspended, String reason, AdminPrincipal admin) {
    Borrower borrower = lock(studentNo);
    if (borrower.isSuspended() == suspended) {
      throw ApiException.conflict(suspended ? "이미 이용 제한된 학번입니다." : "이용 제한되지 않은 학번입니다.");
    }
    String stripped = reason.strip();
    if (suspended) {
      borrower.suspend();
    } else {
      borrower.release();
    }
    RestrictionAction action = suspended ? RestrictionAction.SUSPEND : RestrictionAction.RELEASE;
    histories.save(
        new RestrictionHistory(
            borrower, action, stripped, accounts.getReferenceById(admin.accountId())));
    audit.record(
        admin,
        suspended ? AuditAction.BORROWER_SUSPEND : AuditAction.BORROWER_RELEASE,
        "학번 " + studentNo + (suspended ? " 이용 제한" : " 제한 해제") + " (" + stripped + ")");
    return BorrowerResponse.of(borrower, latestNames().get(studentNo));
  }

  /** 누적 연체 횟수 변경. 제한 상태는 그대로 두고, 3 이상이어도 자동 제한하지 않습니다. */
  @Transactional
  public BorrowerResponse changeLateCount(
      String studentNo, int lateCount, String reason, AdminPrincipal admin) {
    Borrower borrower = lock(studentNo);
    int before = borrower.getLateCount();
    String stripped = reason.strip();
    borrower.changeLateCount(lateCount);
    histories.save(
        new RestrictionHistory(
            borrower,
            RestrictionAction.LATE_COUNT,
            stripped,
            accounts.getReferenceById(admin.accountId())));
    audit.record(
        admin,
        AuditAction.BORROWER_LATE_COUNT,
        "학번 " + studentNo + " 연체 횟수 " + before + " → " + lateCount + " (" + stripped + ")");
    return BorrowerResponse.of(borrower, latestNames().get(studentNo));
  }

  private Borrower find(String studentNo) {
    return borrowers.findById(studentNo).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
  }

  private Borrower lock(String studentNo) {
    return borrowers.findForUpdate(studentNo).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
  }

  private Map<String, String> latestNames() {
    Map<String, String> names = new HashMap<>();
    for (Object[] row : requests.findLatestNames()) {
      names.put((String) row[0], (String) row[1]);
    }
    return names;
  }

  private static LoanHistory toHistory(Loan loan, LocalDateTime now) {
    return new LoanHistory(
        loan.getId(),
        loan.getRequest().getItem().getName(),
        loan.getUnits().stream().map(Unit::getCode).sorted().toList(),
        loan.getIssuedAt(),
        loan.getDueAt(),
        loan.getReturnedAt(),
        loan.isLate(),
        loan.status(now));
  }
}
