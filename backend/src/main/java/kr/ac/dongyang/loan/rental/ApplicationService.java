package kr.ac.dongyang.loan.rental;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.item.UnitStatus;
import kr.ac.dongyang.loan.policy.OperatingCalendar;
import kr.ac.dongyang.loan.policy.OperatingCalendar.OpenStatus;
import kr.ac.dongyang.loan.policy.OperatingCalendarService;
import kr.ac.dongyang.loan.rental.dto.ApplicationRequest;
import kr.ac.dongyang.loan.rental.dto.ApplicationResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학생 대여 신청 접수.
 *
 * <p>신청 단계에서는 재고를 줄이지 않습니다. 고유번호는 관리자가 승인할 때 배정합니다.
 */
@Service
public class ApplicationService {

  private static final String PHONE_PATTERN = "01[016789]\\d{7,8}";

  private final Clock clock;
  private final OperatingCalendarService calendarService;
  private final RentalRequestRepository requests;
  private final ItemRepository items;
  private final UnitRepository units;
  private final BorrowerRepository borrowers;
  private final LoanRepository loans;

  public ApplicationService(
      Clock clock,
      OperatingCalendarService calendarService,
      RentalRequestRepository requests,
      ItemRepository items,
      UnitRepository units,
      BorrowerRepository borrowers,
      LoanRepository loans) {
    this.clock = clock;
    this.calendarService = calendarService;
    this.requests = requests;
    this.items = items;
    this.units = units;
    this.borrowers = borrowers;
    this.loans = loans;
  }

  @Transactional
  public ApplicationResponse apply(ApplicationRequest body) {
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    OperatingCalendar calendar = calendarService.load(now.toLocalDate());

    // 같은 신청서를 다시 보냈으면(네트워크 재시도 등) 새로 접수하지 않고 처음 결과를 돌려줍니다.
    Optional<RentalRequest> existing = requests.findByRequestToken(body.requestToken());
    if (existing.isPresent()) {
      return toResponse(existing.get(), calendar, now);
    }

    // 400: 입력 형식
    if (!Departments.contains(body.faculty(), body.department())) {
      throw ApiException.badRequest("학부와 학과를 다시 선택해 주세요.");
    }
    String phone = body.phone().replace("-", "").strip();
    if (!phone.matches(PHONE_PATTERN)) {
      throw ApiException.badRequest("전화번호를 다시 확인해 주세요. (예: 01012345678)");
    }
    Item item =
        items
            .findById(body.itemId())
            .filter(found -> !found.isRetired())
            .orElseThrow(() -> ApiException.notFound("신청할 수 없는 물품입니다."));

    // 409: 운영 상태·재고
    OpenStatus status = calendar.status(now);
    if (!status.open()) {
      throw ApiException.conflict(status.closedReason());
    }
    if (item.getReturnPolicy() == ReturnPolicy.SAME_DAY && calendar.isPastApplyCutoff(now)) {
      throw ApiException.conflict("당일 반납 물품은 " + calendar.applyCutoffLabel() + "까지 신청할 수 있습니다.");
    }
    if (units.countByItemIdAndStatus(item.getId(), UnitStatus.AVAILABLE) == 0) {
      throw ApiException.conflict("대여 가능한 재고가 없습니다.");
    }

    // 409: 학번 상태
    // 학번 행을 잠가 같은 학번이 여러 기기에서 동시에 신청해도 한 건만 접수합니다.
    // 처음 신청하는 학번이 동시에 들어오면 학번 행 중복 저장이 409로 막힙니다.
    Optional<Borrower> found = borrowers.findForUpdate(body.studentNo());
    if (found.isPresent()) {
      if (found.get().isSuspended()) {
        throw ApiException.conflict("이용이 제한된 학번입니다. 총학생회실에 문의해 주세요.");
      }
      if (loans.existsByRequestBorrowerStudentNoAndReturnedAtIsNull(body.studentNo())) {
        throw ApiException.conflict("반납하지 않은 물품이 있어 신청할 수 없습니다.");
      }
      if (requests.existsByBorrowerStudentNoAndStatus(body.studentNo(), RequestStatus.PENDING)) {
        throw ApiException.conflict("승인 대기 중인 신청이 있어 새로 신청할 수 없습니다.");
      }
    }
    Borrower borrower = found.orElseGet(() -> borrowers.save(new Borrower(body.studentNo())));

    RentalRequest request =
        requests.save(
            new RentalRequest(
                body.requestToken(),
                borrower,
                item,
                body.name().strip(),
                phone,
                body.faculty(),
                body.department(),
                now));
    return toResponse(request, calendar, now);
  }

  private static ApplicationResponse toResponse(
      RentalRequest request, OperatingCalendar calendar, LocalDateTime now) {
    Item item = request.getItem();
    LocalDateTime dueAt =
        calendar.status(now).open()
            ? calendar.dueAt(item.getReturnPolicy(), now).orElse(null)
            : null;
    return new ApplicationResponse(request.getId(), request.getStatus(), item.getName(), dueAt);
  }
}
