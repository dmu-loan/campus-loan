package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.borrower.RestrictionAction;
import kr.ac.dongyang.loan.borrower.RestrictionHistory;
import kr.ac.dongyang.loan.borrower.RestrictionHistoryRepository;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 관리자 학생 목록·이력·이용 제한·연체 횟수 */
class AdminBorrowerApiTests extends AdminApiTestSupport {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 14, 30);

  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RentalRequestRepository requestRepository;
  @Autowired LoanRepository loanRepository;
  @Autowired RestrictionHistoryRepository historyRepository;

  Item umbrella;

  @BeforeEach
  void setUp() {
    clock.set(NOW);
    umbrella = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
  }

  @Test
  void 학생_목록은_학번_순이고_최근_신청서_이름으로_찾으며_제한된_학생만_볼_수_있다() throws Exception {
    request("20235678", "김철수");
    request("20231234", "홍길동(옛 이름)");
    request("20231234", "홍길동");
    borrowerRepository.findById("20235678").orElseThrow().suspend();

    getJson("/api/admin/borrowers")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].studentNo", contains("20231234", "20235678")))
        .andExpect(jsonPath("$[0].name").value("홍길동"))
        .andExpect(jsonPath("$[0].lateCount").value(0));
    getJson("/api/admin/borrowers?q=철수")
        .andExpect(jsonPath("$[*].studentNo", contains("20235678")));
    getJson("/api/admin/borrowers?suspended=true")
        .andExpect(jsonPath("$[*].studentNo", contains("20235678")));
  }

  @Test
  void 학생_이력은_대여와_제한_이력을_최근_것부터_보여_준다() throws Exception {
    Unit unit = unitRepository.save(new Unit(umbrella, "U-1"));
    RentalRequest request = request("20231234", "홍길동");
    request.approve();
    Loan loan =
        loanRepository.save(
            new Loan(request, staff, Set.of(unit), NOW, NOW.plusDays(1), true, true, null, ""));
    Borrower borrower = borrowerRepository.findById("20231234").orElseThrow();
    historyRepository.save(
        new RestrictionHistory(borrower, RestrictionAction.SUSPEND, "누적 연체 3회 자동 제한", null));
    historyRepository.save(
        new RestrictionHistory(borrower, RestrictionAction.RELEASE, "면담 후 해제", account));

    getJson("/api/admin/borrowers/20231234")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("홍길동"))
        .andExpect(jsonPath("$.loans[0].id").value(loan.getId()))
        .andExpect(jsonPath("$.loans[0].itemTitle").value("우산"))
        .andExpect(jsonPath("$.loans[0].unitCodes", contains("U-1")))
        .andExpect(jsonPath("$.loans[0].status").value("RENTED"))
        .andExpect(jsonPath("$.suspensionHistory[*].action", contains("RELEASE", "SUSPEND")))
        .andExpect(jsonPath("$.suspensionHistory[0].actor").value("담당 임원 A"))
        .andExpect(jsonPath("$.suspensionHistory[1].actor").isEmpty());
    getJson("/api/admin/borrowers/29999999").andExpect(status().isNotFound());
  }

  @Test
  void 이용_제한과_해제는_사유와_처리자를_이력에_남기고_같은_상태면_409() throws Exception {
    request("20231234", "홍길동");
    String url = "/api/admin/borrowers/20231234/suspension";

    patchJson(url, "{\"suspended\":true,\"reason\":\"물품 파손\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.suspended").value(true))
        .andExpect(jsonPath("$.name").value("홍길동"));
    patchJson(url, "{\"suspended\":true,\"reason\":\"다시\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 이용 제한된 학번입니다."));
    patchJson(url, "{\"suspended\":false,\"reason\":\"\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("사유를 적어 주세요."));
    patchJson(url, "{\"reason\":\"값 없음\"}").andExpect(status().isBadRequest());
    patchJson(url, "{\"suspended\":false,\"reason\":\"" + "가".repeat(181) + "\"}")
        .andExpect(status().isBadRequest());
    patchJson("/api/admin/borrowers/29999999/suspension", "{\"suspended\":true,\"reason\":\"x\"}")
        .andExpect(status().isNotFound());
    flushAndClear();

    RestrictionHistory history =
        historyRepository.findByBorrowerStudentNoOrderByIdDesc("20231234").get(0);
    assertThat(history.getAction()).isEqualTo(RestrictionAction.SUSPEND);
    assertThat(history.getReason()).isEqualTo("물품 파손");
    assertThat(history.getActor().getUsername()).isEqualTo("staff1");
  }

  @Test
  void 연체_횟수를_바꿔도_제한_상태는_그대로이고_이력에_LATE_COUNT로_남는다() throws Exception {
    request("20231234", "홍길동");
    String url = "/api/admin/borrowers/20231234/late-count";

    patchJson(url, "{\"lateCount\":5,\"reason\":\"기존 기록 이관\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lateCount").value(5))
        .andExpect(jsonPath("$.suspended").value(false));
    patchJson(url, "{\"lateCount\":-1,\"reason\":\"x\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("연체 횟수는 0 이상으로 입력해 주세요."));
    flushAndClear();

    assertThat(historyRepository.findByBorrowerStudentNoOrderByIdDesc("20231234"))
        .extracting(RestrictionHistory::getAction)
        .containsExactly(RestrictionAction.LATE_COUNT);
  }

  private RentalRequest request(String studentNo, String name) {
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
            NOW));
  }
}
