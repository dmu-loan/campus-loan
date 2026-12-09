package kr.ac.dongyang.loan.rental;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.item.UnitStatus;
import kr.ac.dongyang.loan.notification.SmsService;
import kr.ac.dongyang.loan.notification.SmsType;
import kr.ac.dongyang.loan.policy.OperatingCalendar;
import kr.ac.dongyang.loan.policy.OperatingCalendar.OpenStatus;
import kr.ac.dongyang.loan.policy.OperatingCalendarService;
import kr.ac.dongyang.loan.rental.dto.AdminApplicationDetailResponse;
import kr.ac.dongyang.loan.rental.dto.AdminApplicationResponse;
import kr.ac.dongyang.loan.rental.dto.ApproveRequest;
import kr.ac.dongyang.loan.rental.dto.LoanResponse;
import kr.ac.dongyang.loan.rental.dto.StaffRef;
import kr.ac.dongyang.loan.rental.dto.UnitRef;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 신청 목록·상세·승인·취소 */
@Service
public class AdminApplicationService {

  private static final String NOT_FOUND = "없는 신청입니다.";

  private final Clock clock;
  private final OperatingCalendarService calendarService;
  private final RentalRequestRepository requests;
  private final LoanRepository loans;
  private final UnitRepository units;
  private final BorrowerRepository borrowers;
  private final StaffRepository staffs;
  private final SmsService sms;
  private final AuditService audit;

  public AdminApplicationService(
      Clock clock,
      OperatingCalendarService calendarService,
      RentalRequestRepository requests,
      LoanRepository loans,
      UnitRepository units,
      BorrowerRepository borrowers,
      StaffRepository staffs,
      SmsService sms,
      AuditService audit) {
    this.clock = clock;
    this.calendarService = calendarService;
    this.requests = requests;
    this.loans = loans;
    this.units = units;
    this.borrowers = borrowers;
    this.staffs = staffs;
    this.sms = sms;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public List<AdminApplicationResponse> list(RequestStatus status, String q) {
    String keyword = q == null ? "" : q.strip();
    return requests.search(status, keyword).stream().map(AdminApplicationResponse::from).toList();
  }

  @Transactional(readOnly = true)
  public AdminApplicationDetailResponse detail(Long id) {
    RentalRequest request =
        requests.findById(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    LocalDateTime now = now();
    OperatingCalendar calendar = calendarService.load(now.toLocalDate());
    LocalDateTime dueAt =
        calendar.status(now).open()
            ? calendar.dueAt(request.getItem().getReturnPolicy(), now).orElse(null)
            : null;
    List<UnitRef> available =
        units
            .findByItemIdAndStatusOrderByIdAsc(request.getItem().getId(), UnitStatus.AVAILABLE)
            .stream()
            .map(UnitRef::from)
            .toList();
    List<StaffRef> staffOptions =
        staffs.findByActiveTrueOrderByIdAsc().stream().map(StaffRef::from).toList();
    return AdminApplicationDetailResponse.of(request, available, staffOptions, dueAt);
  }

  /**
   * 신청을 승인하고 대여 기록을 만듭니다.
   *
   * <p>학번 → 신청 → 고유번호 순서로 행을 잠급니다. 학생 신청 접수(학번 → 대여·신청)와 같은 순서여서, 학생이 다시 신청하는 순간 승인해도 서로 기다리다 교착에
   * 빠지지 않습니다. 두 관리자가 같은 신청이나 같은 고유번호를 동시에 승인하면 뒤에 온 쪽은 409를 받고, 트랜잭션이 통째로 되돌려져 아무것도 바뀌지 않습니다.
   */
  @Transactional
  public LoanResponse approve(Long id, ApproveRequest body, AdminPrincipal admin) {
    LocalDateTime now = now();
    String studentNo =
        requests.findStudentNoById(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    Borrower borrower = borrowers.findForUpdate(studentNo).orElseThrow();
    RentalRequest request =
        requests.findForUpdate(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    if (!request.isPending()) {
      throw ApiException.conflict("이미 처리된 신청입니다. 목록을 새로고침해 주세요.");
    }

    // 400: 입력값
    boolean depositReceived = body.depositReceived();
    boolean cardReceived = body.cardReceived();
    String exceptionReason = blankToNull(body.exceptionReason());
    if (depositReceived && cardReceived) {
      exceptionReason = null;
    } else if (exceptionReason == null) {
      throw ApiException.badRequest("보증금이나 학생증을 받지 않았으면 예외 사유를 적어 주세요.");
    }
    Staff staff =
        staffs
            .findById(body.staffId())
            .filter(Staff::isActive)
            .orElseThrow(() -> ApiException.badRequest("담당 임원을 다시 선택해 주세요."));

    // 409: 운영 상태
    Item item = request.getItem();
    OperatingCalendar calendar = calendarService.load(now.toLocalDate());
    OpenStatus status = calendar.status(now);
    if (!status.open()) {
      throw ApiException.conflict(status.closedReason());
    }
    LocalDateTime dueAt =
        calendar
            .dueAt(item.getReturnPolicy(), now)
            .orElseThrow(() -> ApiException.conflict("반납 기한을 정할 수 없습니다. 운영 설정을 확인해 주세요."));

    // 409: 학번 상태
    if (borrower.isSuspended()) {
      throw ApiException.conflict("이용이 제한된 학번입니다.");
    }
    if (loans.existsByRequestBorrowerStudentNoAndReturnedAtIsNull(studentNo)) {
      throw ApiException.conflict("반납하지 않은 물품이 있는 학번입니다.");
    }

    // 고유번호: 신청 물품의 번호인지(400), 아직 대여 가능한지(409)
    Set<Long> unitIds = new LinkedHashSet<>(body.unitIds());
    List<Unit> picked = units.findAllForUpdate(unitIds);
    if (picked.size() != unitIds.size()
        || picked.stream().anyMatch(u -> !u.getItem().getId().equals(item.getId()))) {
      throw ApiException.badRequest("고유번호를 다시 선택해 주세요.");
    }
    if (picked.stream().anyMatch(u -> u.getStatus() != UnitStatus.AVAILABLE)) {
      throw ApiException.conflict("다른 관리자가 먼저 배정했거나 사용할 수 없는 고유번호입니다. 목록을 새로고침해 주세요.");
    }

    picked.forEach(Unit::rent);
    request.approve();
    Loan loan =
        loans.save(
            new Loan(
                request,
                staff,
                new LinkedHashSet<>(picked),
                now,
                dueAt,
                depositReceived,
                cardReceived,
                exceptionReason,
                body.memo() == null ? "" : body.memo().strip()));

    sms.queue(loan, SmsType.APPROVED);
    audit.record(admin, AuditAction.APPLICATION_APPROVE, "신청 #" + id + " 승인 · 대여 #" + loan.getId());
    return LoanResponse.of(loan, now);
  }

  @Transactional
  public void cancel(Long id, String reason, AdminPrincipal admin) {
    RentalRequest request =
        requests.findForUpdate(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    if (!request.isPending()) {
      throw ApiException.conflict("대기 중인 신청만 취소할 수 있습니다.");
    }
    String stripped = reason.strip();
    request.cancel(stripped);
    audit.record(admin, AuditAction.APPLICATION_CANCEL, "신청 #" + id + " 취소 (" + stripped + ")");
  }

  private LocalDateTime now() {
    return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
