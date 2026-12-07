package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.UUID;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.borrower.RestrictionAction;
import kr.ac.dongyang.loan.borrower.RestrictionHistory;
import kr.ac.dongyang.loan.borrower.RestrictionHistoryRepository;
import kr.ac.dongyang.loan.global.audit.AuditLog;
import kr.ac.dongyang.loan.global.audit.AuditLogRepository;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.item.UnitStatus;
import kr.ac.dongyang.loan.notification.SmsLog;
import kr.ac.dongyang.loan.notification.SmsLogRepository;
import kr.ac.dongyang.loan.notification.SmsStatus;
import kr.ac.dongyang.loan.notification.SmsType;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.rental.RequestStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.test.web.servlet.ResultActions;

/** 관리자 신청 승인·취소, 대여 목록·반납·반환·지각 정정 */
class AdminLoanApiTests extends AdminApiTestSupport {

  // 2026-12-09(수) 14:30
  private static final LocalDateTime WED_AFTERNOON = LocalDateTime.of(2026, 12, 9, 14, 30);

  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RentalRequestRepository requestRepository;
  @Autowired RestrictionHistoryRepository historyRepository;
  @Autowired SmsLogRepository smsRepository;
  @Autowired AuditLogRepository auditRepository;

  Item umbrella;
  Unit unit1;
  Unit unit2;

  @BeforeEach
  void setUp() {
    clock.set(WED_AFTERNOON);
    umbrella = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, "상태를 확인하세요.", 1));
    unit1 = unitRepository.save(new Unit(umbrella, umbrella.getId() + "-1"));
    unit2 = unitRepository.save(new Unit(umbrella, umbrella.getId() + "-2"));
  }

  // ---------------------------------------------------------------- 신청 목록·상세

  @Test
  void 신청_목록은_대기_중인_신청을_신청_순으로_보여_주고_이름이나_학번으로_찾는다() throws Exception {
    RentalRequest first = request("20231234", "홍길동", WED_AFTERNOON.minusHours(2));
    request("20235678", "김철수", WED_AFTERNOON.minusHours(1));

    getJson("/api/admin/applications")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].name", contains("홍길동", "김철수")))
        .andExpect(jsonPath("$[0].id").value(first.getId()))
        .andExpect(jsonPath("$[0].studentNo").value("20231234"))
        .andExpect(jsonPath("$[0].itemTitle").value("우산"))
        .andExpect(jsonPath("$[0].createdAt").value("2026-12-09T12:30:00"))
        .andExpect(jsonPath("$[0].cancelReason").isEmpty());
    getJson("/api/admin/applications?q=5678").andExpect(jsonPath("$[*].name", contains("김철수")));
    getJson("/api/admin/applications?status=APPROVED").andExpect(jsonPath("$.length()").value(0));
    getJson("/api/admin/applications?status=WRONG").andExpect(status().isBadRequest());
  }

  @Test
  void 신청_상세는_배정할_수_있는_고유번호와_담당_임원과_예상_반납_기한을_준다() throws Exception {
    RentalRequest request = request("20231234", "홍길동", WED_AFTERNOON);
    setStatus(unit2, UnitStatus.DISABLED);

    getJson("/api/admin/applications/" + request.getId())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("홍길동"))
        .andExpect(jsonPath("$.availableUnits[*].code", contains(unit1.getCode())))
        .andExpect(jsonPath("$.staffOptions[*].name", contains("담당 임원 A")))
        .andExpect(jsonPath("$.dueAt").value("2026-12-10T17:00:00"))
        .andExpect(jsonPath("$.pickupNote").value("상태를 확인하세요."));
    getJson("/api/admin/applications/999999").andExpect(status().isNotFound());
  }

  // ---------------------------------------------------------------- 승인

  @Test
  void 승인하면_고유번호가_대여_중이_되고_대여_기록과_승인_문자와_작업_이력이_남는다() throws Exception {
    RentalRequest request = request("20231234", "홍길동", WED_AFTERNOON);

    approve(request, unit1)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("RENTED"))
        .andExpect(jsonPath("$.applicationId").value(request.getId()))
        .andExpect(jsonPath("$.units[*].code", contains(unit1.getCode())))
        .andExpect(jsonPath("$.staff.name").value("담당 임원 A"))
        .andExpect(jsonPath("$.issuedAt").value("2026-12-09T14:30:00"))
        .andExpect(jsonPath("$.dueAt").value("2026-12-10T17:00:00"))
        .andExpect(jsonPath("$.memo").value("야구공 1개"));
    flushAndClear();

    assertThat(unitRepository.findById(unit1.getId()).orElseThrow().getStatus())
        .isEqualTo(UnitStatus.RENTED);
    assertThat(requestRepository.findById(request.getId()).orElseThrow().getStatus())
        .isEqualTo(RequestStatus.APPROVED);
    SmsLog sms = smsRepository.findAll().get(0);
    assertThat(sms.getType()).isEqualTo(SmsType.APPROVED);
    assertThat(sms.getStatus()).isEqualTo(SmsStatus.PENDING);
    assertThat(sms.getContent()).contains("우산", unit1.getCode(), "12월 10일(목) 17:00");
    AuditLog log = auditRepository.findByOrderByIdDesc(Limit.of(1)).get(0);
    assertThat(log.getActor()).isEqualTo("담당 임원 A");
    assertThat(log.getDetail()).startsWith("신청 #" + request.getId() + " 승인");
  }

  @Test
  void 고유번호를_고르지_않았거나_보증금을_안_받았는데_사유가_없으면_400() throws Exception {
    RentalRequest request = request("20231234", "홍길동", WED_AFTERNOON);

    postJson(approveUrl(request), approveJson("", true, true, null))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("배정할 고유번호를 선택해 주세요."));
    postJson(approveUrl(request), approveJson(unit1.getId().toString(), false, true, null))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("보증금이나 학생증을 받지 않았으면 예외 사유를 적어 주세요."));
    postJson(approveUrl(request), approveJson(unit1.getId().toString(), false, true, "\"현금 없음\""))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.exceptionReason").value("현금 없음"));
  }

  @Test
  void 이미_처리된_신청이나_먼저_배정된_고유번호면_409이고_아무것도_바뀌지_않는다() throws Exception {
    RentalRequest first = request("20231234", "홍길동", WED_AFTERNOON);
    RentalRequest second = request("20235678", "김철수", WED_AFTERNOON);
    approve(first, unit1).andExpect(status().isOk());

    approve(first, unit2)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 처리된 신청입니다. 목록을 새로고침해 주세요."));
    postJson(approveUrl(second), approveJson(unit2.getId() + "," + unit1.getId(), true, true, null))
        .andExpect(status().isConflict());
    flushAndClear();

    assertThat(requestRepository.findById(second.getId()).orElseThrow().isPending()).isTrue();
    assertThat(unitRepository.findById(unit2.getId()).orElseThrow().getStatus())
        .isEqualTo(UnitStatus.AVAILABLE);
  }

  @Test
  void 운영시간_외나_이용_제한_학번이나_미반납_학번은_승인할_수_없다() throws Exception {
    RentalRequest request = request("20231234", "홍길동", WED_AFTERNOON);

    clock.set(LocalDateTime.of(2026, 12, 9, 18, 0));
    approve(request, unit1)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("운영시간이 아닙니다. (운영 시간 09:00~17:00)"));

    clock.set(WED_AFTERNOON);
    RentalRequest other = request("20231234", "홍길동", WED_AFTERNOON);
    approve(other, unit2).andExpect(status().isOk());
    approve(request, unit1)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("반납하지 않은 물품이 있는 학번입니다."));

    RentalRequest suspended = request("20239999", "이영희", WED_AFTERNOON);
    borrowerRepository.findById("20239999").orElseThrow().suspend();
    approve(suspended, unit1)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이용이 제한된 학번입니다."));
  }

  // ---------------------------------------------------------------- 취소

  @Test
  void 취소하면_사유와_함께_CANCELED로_남고_다시_취소할_수_없다() throws Exception {
    RentalRequest request = request("20231234", "홍길동", WED_AFTERNOON);

    postJson(cancelUrl(request), "{\"reason\":\" \"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("취소 사유를 적어 주세요."));
    postJson(cancelUrl(request), "{\"reason\":\"학생 요청으로 취소\"}").andExpect(status().isNoContent());
    postJson(cancelUrl(request), "{\"reason\":\"다시\"}").andExpect(status().isConflict());

    getJson("/api/admin/applications?status=CANCELED")
        .andExpect(jsonPath("$[0].cancelReason").value("학생 요청으로 취소"));
  }

  // ---------------------------------------------------------------- 반납·반환

  @Test
  void 기한_안에_반납하면_고유번호가_돌아오고_모두_돌려주면_완료된다() throws Exception {
    Number loanId = approvedLoan("20231234", unit1);
    clock.set(LocalDateTime.of(2026, 12, 10, 16, 0));

    postJson(returnUrl(loanId), "{\"depositReturned\":true,\"cardReturned\":true}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.late").value(false))
        .andExpect(jsonPath("$.returnedAt").value("2026-12-10T16:00:00"));
    postJson(returnUrl(loanId), "{}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 반납된 대여입니다."));
    flushAndClear();

    assertThat(unitRepository.findById(unit1.getId()).orElseThrow().getStatus())
        .isEqualTo(UnitStatus.AVAILABLE);
    assertThat(smsRepository.findAll()).extracting(SmsLog::getType).contains(SmsType.RETURNED);
  }

  @Test
  void 나중에_돌려주는_항목이_있으면_반환_대기였다가_settle로_완료된다() throws Exception {
    Number loanId = approvedLoan("20231234", unit1);

    postJson(settleUrl(loanId), "{\"depositReturned\":true}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("반납 전인 대여입니다. 먼저 반납 처리해 주세요."));
    postJson(returnUrl(loanId), "{\"depositReturned\":false,\"cardReturned\":true}")
        .andExpect(jsonPath("$.status").value("AWAITING_SETTLEMENT"))
        .andExpect(jsonPath("$.cardReturned").value(true));
    postJson(settleUrl(loanId), "{\"depositReturned\":true,\"cardReturned\":false}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.cardReturned").value(true));
  }

  @Test
  void 기한이_지나_반납하면_지각이고_연체가_3회가_되면_자동으로_이용_제한된다() throws Exception {
    borrowerRepository.save(new Borrower("20231234")).changeLateCount(2);
    Number loanId = approvedLoan("20231234", unit1);
    clock.set(LocalDateTime.of(2026, 12, 10, 17, 1));

    getJson("/api/admin/loans/" + loanId).andExpect(jsonPath("$.status").value("OVERDUE"));
    postJson(returnUrl(loanId), "{\"depositReturned\":true,\"cardReturned\":true}")
        .andExpect(jsonPath("$.late").value(true));
    flushAndClear();

    Borrower borrower = borrowerRepository.findById("20231234").orElseThrow();
    assertThat(borrower.getLateCount()).isEqualTo(3);
    assertThat(borrower.isSuspended()).isTrue();
    RestrictionHistory history =
        historyRepository.findByBorrowerStudentNoOrderByIdDesc("20231234").get(0);
    assertThat(history.getAction()).isEqualTo(RestrictionAction.SUSPEND);
    assertThat(history.getActor()).isNull();
  }

  @Test
  void 지각_정정은_연체_횟수를_바꾸고_이력에_남기며_같은_값이면_409() throws Exception {
    Number loanId = approvedLoan("20231234", unit1);
    clock.set(LocalDateTime.of(2026, 12, 11, 10, 0));
    postJson(returnUrl(loanId), "{\"depositReturned\":true,\"cardReturned\":true}");

    patchJson("/api/admin/loans/" + loanId + "/late", "{\"late\":true,\"reason\":\"x\"}")
        .andExpect(status().isConflict());
    patchJson("/api/admin/loans/" + loanId + "/late", "{\"late\":false,\"reason\":\"기한 내 반납함 확인\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.late").value(false));
    flushAndClear();

    assertThat(borrowerRepository.findById("20231234").orElseThrow().getLateCount()).isZero();
    RestrictionHistory history =
        historyRepository.findByBorrowerStudentNoOrderByIdDesc("20231234").get(0);
    assertThat(history.getAction()).isEqualTo(RestrictionAction.LATE_FIX);
    assertThat(history.getReason()).isEqualTo("기한 내 반납함 확인");
    assertThat(history.getActor().getUsername()).isEqualTo("staff1");
  }

  // ---------------------------------------------------------------- 대여 목록

  @Test
  void 대여_목록은_상태와_검색어와_승인일로_거른다() throws Exception {
    Number overdue = approvedLoan("20231234", unit1);
    clock.set(LocalDateTime.of(2026, 12, 11, 10, 0));
    Number rented = approvedLoan("20235678", unit2);

    getJson("/api/admin/loans")
        .andExpect(jsonPath("$[*].id", contains(rented.intValue(), overdue.intValue())));
    getJson("/api/admin/loans?status=OVERDUE")
        .andExpect(jsonPath("$[*].id", contains(overdue.intValue())));
    getJson("/api/admin/loans?q=" + unit2.getCode())
        .andExpect(jsonPath("$[*].id", contains(rented.intValue())));
    getJson("/api/admin/loans?from=2026-12-10&to=2026-12-11")
        .andExpect(jsonPath("$[*].id", contains(rented.intValue())));
    getJson("/api/admin/loans?from=2026-12-11&to=2026-12-10").andExpect(status().isBadRequest());
    getJson("/api/admin/loans?status=LOST").andExpect(status().isBadRequest());
    getJson("/api/admin/loans/999999").andExpect(status().isNotFound());
  }

  // ---------------------------------------------------------------- helpers

  private RentalRequest request(String studentNo, String name, LocalDateTime at) {
    Borrower borrower =
        borrowerRepository
            .findById(studentNo)
            .orElseGet(() -> borrowerRepository.save(new Borrower(studentNo)));
    return requestRepository.save(
        new RentalRequest(
            UUID.randomUUID().toString(),
            borrower,
            umbrella,
            name,
            "01012345678",
            "컴퓨터공학부",
            "웹응용소프트웨어공학과",
            at));
  }

  /** 신청을 만들고 승인한 뒤 대여 ID를 돌려줍니다. */
  private Number approvedLoan(String studentNo, Unit unit) throws Exception {
    RentalRequest request = request(studentNo, "홍길동", LocalDateTime.now(clock));
    String json =
        approve(request, unit)
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return Long.valueOf(
        json.replaceAll("^\\{\"id\":(\\d+).*", "$1").replaceAll("(?s)[^0-9].*", ""));
  }

  private ResultActions approve(RentalRequest request, Unit unit) throws Exception {
    return postJson(approveUrl(request), approveJson(unit.getId().toString(), true, true, null));
  }

  private String approveJson(String unitIds, boolean deposit, boolean card, String reason) {
    return """
    {"unitIds":[%s],"staffId":%d,"depositReceived":%b,"cardReceived":%b,
     "exceptionReason":%s,"memo":"야구공 1개"}
    """
        .formatted(unitIds, staff.getId(), deposit, card, reason);
  }

  private void setStatus(Unit unit, UnitStatus status) {
    em.flush();
    em.createQuery("update Unit u set u.status = :status where u.id = :id")
        .setParameter("status", status)
        .setParameter("id", unit.getId())
        .executeUpdate();
    em.clear();
  }

  private static String approveUrl(RentalRequest r) {
    return "/api/admin/applications/" + r.getId() + "/approve";
  }

  private static String cancelUrl(RentalRequest r) {
    return "/api/admin/applications/" + r.getId() + "/cancel";
  }

  private static String returnUrl(Number loanId) {
    return "/api/admin/loans/" + loanId + "/return";
  }

  private static String settleUrl(Number loanId) {
    return "/api/admin/loans/" + loanId + "/settle";
  }
}
