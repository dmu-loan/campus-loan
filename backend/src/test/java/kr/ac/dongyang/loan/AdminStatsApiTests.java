package kr.ac.dongyang.loan;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.global.audit.AuditLog;
import kr.ac.dongyang.loan.global.audit.AuditLogRepository;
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

/**
 * 대시보드·통계·작업 이력.
 *
 * <p>오늘 2026-12-09(수) 14:30 기준 대여 4건:
 *
 * <ul>
 *   <li>A 우산 12-09(수) 10:00 승인, 대여 중
 *   <li>B 농구공 12-08(화) 13:00 승인, 기한 12-08 17:00 지남 (연체)
 *   <li>C 우산 12-07(월) 16:00 승인, 12-08 18:00 지각 반납, 보증금 미반환 (반환 대기, 1560분)
 *   <li>D 농구공 11-20(금) 09:30 승인, 11:30 반납 완료 (120분)
 * </ul>
 */
class AdminStatsApiTests extends AdminApiTestSupport {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 14, 30);

  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RentalRequestRepository requestRepository;
  @Autowired LoanRepository loanRepository;
  @Autowired AuditLogRepository auditRepository;

  Item umbrella;
  Item ball;
  int seq;

  @BeforeEach
  void setUp() {
    clock.set(NOW);
    umbrella = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    ball = itemRepository.save(new Item("농구공", ReturnPolicy.SAME_DAY, null, 2));

    loan(umbrella, at(12, 9, 10, 0), at(12, 10, 17, 0), null, true);
    loan(ball, at(12, 8, 13, 0), at(12, 8, 17, 0), null, true);
    Loan c = loan(umbrella, at(12, 7, 16, 0), at(12, 8, 17, 0), at(12, 8, 18, 0), false);
    c.settle(false, true);
    loan(ball, at(11, 20, 9, 30), at(11, 20, 17, 0), at(11, 20, 11, 30), true);
    request(umbrella, at(12, 9, 13, 0)); // 승인 대기
  }

  @Test
  void 대시보드는_오늘_신청과_상태별_대여_수와_최근_7일_승인_건수를_준다() throws Exception {
    getJson("/api/admin/dashboard")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.now").value("2026-12-09T14:30:00"))
        .andExpect(jsonPath("$.todayApplications").value(2))
        .andExpect(jsonPath("$.pendingApplications").value(1))
        .andExpect(jsonPath("$.rentedLoans").value(1))
        .andExpect(jsonPath("$.overdueLoans").value(1))
        .andExpect(jsonPath("$.awaitingSettlement").value(1))
        .andExpect(jsonPath("$.week.daily.length()").value(7))
        .andExpect(jsonPath("$.week.daily[0].date").value("2026-12-03"))
        .andExpect(jsonPath("$.week.daily[*].count", contains(0, 0, 0, 0, 1, 1, 1)))
        .andExpect(jsonPath("$.week.items[*].title", contains("우산", "농구공")))
        .andExpect(jsonPath("$.week.items[0].count").value(2));
  }

  @Test
  void 통계는_반납된_건_기준으로_평균_시간과_지각률을_내고_0건_구간도_포함한다() throws Exception {
    getJson("/api/admin/stats?from=2026-11-01&to=2026-12-09&period=month")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.approved").value(4))
        .andExpect(jsonPath("$.summary.averageMinutes").value(840))
        .andExpect(jsonPath("$.summary.unreturned").value(2))
        .andExpect(jsonPath("$.summary.awaitingSettlement").value(1))
        .andExpect(jsonPath("$.summary.late").value(1))
        .andExpect(jsonPath("$.summary.lateRate").value(50.0))
        .andExpect(jsonPath("$.trend[*].label", contains("2026-11", "2026-12")))
        .andExpect(jsonPath("$.trend[*].count", contains(1, 3)))
        .andExpect(jsonPath("$.byItem[*].label", contains("우산", "농구공")))
        .andExpect(jsonPath("$.byItem[0].itemId").value(umbrella.getId()))
        .andExpect(jsonPath("$.byItem[*].count", contains(2, 2)))
        .andExpect(jsonPath("$.byWeekday[*].label", contains("월", "화", "수", "목", "금", "토", "일")))
        .andExpect(jsonPath("$.byWeekday[*].count", contains(1, 1, 1, 0, 1, 0, 0)))
        .andExpect(jsonPath("$.byHour[*].label", contains("09–12시", "12–15시", "15–18시", "그 외")))
        .andExpect(jsonPath("$.byHour[*].count", contains(2, 1, 1, 0)));
  }

  @Test
  void 이름이_같은_물품도_물품별로_따로_센다() throws Exception {
    Item another = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 3));
    loan(another, at(12, 9, 11, 0), at(12, 10, 17, 0), null, true);

    getJson("/api/admin/stats?from=2026-11-01&to=2026-12-09")
        .andExpect(jsonPath("$.byItem[*].label", contains("우산", "농구공", "우산")))
        .andExpect(
            jsonPath(
                "$.byItem[*].itemId",
                contains(
                    umbrella.getId().intValue(),
                    ball.getId().intValue(),
                    another.getId().intValue())))
        .andExpect(jsonPath("$.byItem[*].count", contains(2, 2, 1)));
  }

  @Test
  void 기간을_주지_않으면_최근_30일이고_주별_추이는_월요일_날짜로_묶는다() throws Exception {
    getJson("/api/admin/stats?period=week&itemId=" + umbrella.getId())
        .andExpect(jsonPath("$.summary.approved").value(2))
        .andExpect(jsonPath("$.trend[0].label").value("2026-11-09"))
        .andExpect(jsonPath("$.trend[-1].label").value("2026-12-07"))
        .andExpect(jsonPath("$.trend[-1].count").value(2))
        .andExpect(jsonPath("$.byItem[*].label", contains("우산")));
    getJson("/api/admin/stats?from=2026-01-01&to=2026-01-31")
        .andExpect(jsonPath("$.summary.approved").value(0))
        .andExpect(jsonPath("$.summary.averageMinutes").isEmpty())
        .andExpect(jsonPath("$.summary.lateRate").isEmpty())
        .andExpect(jsonPath("$.trend.length()").value(31));
  }

  @Test
  void 통계_입력_오류는_400_없는_물품은_404() throws Exception {
    getJson("/api/admin/stats?period=year").andExpect(status().isBadRequest());
    getJson("/api/admin/stats?from=2026-12-09&to=2026-12-01").andExpect(status().isBadRequest());
    getJson("/api/admin/stats?from=2026-12").andExpect(status().isBadRequest());
    getJson("/api/admin/stats?itemId=999999").andExpect(status().isNotFound());
  }

  @Test
  void 작업_이력은_최근_것부터이고_시스템_작업은_actor가_null이다() throws Exception {
    auditRepository.save(new AuditLog("담당 임원 A", "APPLICATION_APPROVE", "신청 #1 승인 · 대여 #1"));
    auditRepository.save(new AuditLog(AuditLog.SYSTEM, "AUTO_SUSPEND", "학번 20231234 자동 이용 제한"));

    getJson("/api/admin/audit?limit=2")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].detail", contains("학번 20231234 자동 이용 제한", "신청 #1 승인 · 대여 #1")))
        .andExpect(jsonPath("$[0].actor").isEmpty())
        .andExpect(jsonPath("$[1].actor").value("담당 임원 A"))
        .andExpect(jsonPath("$[0].happenedAt").isNotEmpty());
    getJson("/api/admin/audit?limit=0").andExpect(status().isBadRequest());
    getJson("/api/admin/audit?limit=501").andExpect(status().isBadRequest());
    getJson("/api/admin/audit?limit=abc").andExpect(status().isBadRequest());
  }

  // ---------------------------------------------------------------- helpers

  private Loan loan(
      Item item,
      LocalDateTime issuedAt,
      LocalDateTime dueAt,
      LocalDateTime returnedAt,
      boolean depositReturned) {
    RentalRequest request = request(item, issuedAt.minusMinutes(10));
    request.approve();
    Unit unit = unitRepository.save(new Unit(item, "S-" + (++seq)));
    Loan loan =
        loanRepository.save(
            new Loan(request, staff, Set.of(unit), issuedAt, dueAt, true, true, null, ""));
    if (returnedAt != null) {
      loan.markReturned(returnedAt, depositReturned, true);
    }
    return loan;
  }

  private RentalRequest request(Item item, LocalDateTime createdAt) {
    String studentNo = "2023%04d".formatted(++seq);
    Borrower borrower = borrowerRepository.save(new Borrower(studentNo));
    return requestRepository.save(
        new RentalRequest(
            UUID.randomUUID().toString(),
            borrower,
            item,
            "학생" + seq,
            "01012345678",
            "컴퓨터공학부",
            "웹응용소프트웨어공학과",
            createdAt));
  }

  private static LocalDateTime at(int month, int day, int hour, int minute) {
    return LocalDateTime.of(2026, month, day, hour, minute);
  }
}
