package kr.ac.dongyang.loan;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.policy.Closure;
import kr.ac.dongyang.loan.policy.ClosureRepository;
import kr.ac.dongyang.loan.policy.Holiday;
import kr.ac.dongyang.loan.policy.HolidayRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 관리자 운영 정책·대여 중단 기간·공휴일 */
class AdminPolicyApiTests extends AdminApiTestSupport {

  // 2026-12-09(수) 14:30
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 14, 30);

  @Autowired ClosureRepository closureRepository;
  @Autowired HolidayRepository holidayRepository;
  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;

  @BeforeEach
  void setUp() {
    clock.set(NOW);
  }

  @Test
  void 운영_정책을_조회하고_바꾸면_학생_홈에_바로_반영된다() throws Exception {
    Item umbrella = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    unitRepository.save(new Unit(umbrella, "U-1"));

    getJson("/api/admin/policy")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.weekdays", contains(1, 2, 3, 4, 5)))
        .andExpect(jsonPath("$.opens").value("09:00:00"))
        .andExpect(jsonPath("$.useHolidays").value(true));

    // 수요일을 빼고 목요일도 쉬면, 오늘은 운영하지 않음
    putJson(
            "/api/admin/policy",
            """
            {"weekdays":[5,1,2],"opens":"10:00","closes":"18:00",
             "applyCutoff":"17:30","useHolidays":false}
            """)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.weekdays", contains(1, 2, 5)))
        .andExpect(jsonPath("$.closes").value("18:00:00"))
        .andExpect(jsonPath("$.useHolidays").value(false));

    mvc.perform(MockMvcRequestBuilders.get("/api/home"))
        .andExpect(jsonPath("$.open").value(false))
        .andExpect(jsonPath("$.closedReason").value("운영하지 않는 요일입니다."))
        .andExpect(jsonPath("$.policy.applyCutoff").value("17:30:00"));
  }

  @Test
  void 요일이_중복되거나_시각_순서가_맞지_않으면_400() throws Exception {
    putJson("/api/admin/policy", policy("[1,1]", "09:00", "17:00", "16:30"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("운영 요일이 중복되었습니다."));
    putJson("/api/admin/policy", policy("[8]", "09:00", "17:00", "16:30"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("운영 요일은 1(월)~7(일)로 보내 주세요."));
    putJson("/api/admin/policy", policy("[]", "09:00", "17:00", "16:30"))
        .andExpect(status().isBadRequest());
    putJson("/api/admin/policy", policy("[1]", "17:00", "09:00", "10:00"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("운영 시작 시각은 종료 시각보다 빨라야 합니다."));
    putJson("/api/admin/policy", policy("[1]", "09:00", "17:00", "17:30"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("신청 마감 시각은 운영 시작~종료 시각 사이여야 합니다."));
    putJson("/api/admin/policy", "{\"weekdays\":[1]}").andExpect(status().isBadRequest());
  }

  @Test
  void 대여_중단_기간을_추가하고_지난_기간은_기본_목록에서_빠지며_삭제할_수_있다() throws Exception {
    closureRepository.save(
        new Closure(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 3), "지난 기간"));

    String json =
        postJson(
                "/api/admin/closures",
                "{\"startsOn\":\"2026-12-14\",\"endsOn\":\"2026-12-18\",\"reason\":\"기말고사 기간\"}")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.startsOn").value("2026-12-14"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    Number id = com.jayway.jsonpath.JsonPath.read(json, "$.id");

    getJson("/api/admin/closures").andExpect(jsonPath("$[*].reason", contains("기말고사 기간")));
    getJson("/api/admin/closures?includePast=true")
        .andExpect(jsonPath("$[*].reason", contains("지난 기간", "기말고사 기간")));

    delete("/api/admin/closures/" + id).andExpect(status().isNoContent());
    delete("/api/admin/closures/" + id).andExpect(status().isNotFound());
  }

  @Test
  void 종료일이_시작일보다_빠르거나_사유가_없으면_400() throws Exception {
    postJson(
            "/api/admin/closures",
            "{\"startsOn\":\"2026-12-18\",\"endsOn\":\"2026-12-14\",\"reason\":\"x\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("종료일은 시작일과 같거나 뒤여야 합니다."));
    postJson("/api/admin/closures", "{\"startsOn\":\"2026-12-14\",\"endsOn\":\"2026-12-14\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("사유를 입력해 주세요."));
    postJson(
            "/api/admin/closures",
            "{\"startsOn\":\"2026-13-01\",\"endsOn\":\"2026-12-14\",\"reason\":\"x\"}")
        .andExpect(status().isBadRequest());
  }

  @Test
  void 공휴일은_연도별로_날짜_순이다() throws Exception {
    holidayRepository.save(new Holiday(LocalDate.of(2026, 12, 25), "기독탄신일", NOW));
    holidayRepository.save(new Holiday(LocalDate.of(2026, 10, 9), "한글날", NOW));
    holidayRepository.save(new Holiday(LocalDate.of(2027, 1, 1), "1월1일", NOW));

    getJson("/api/admin/holidays")
        .andExpect(jsonPath("$[*].name", contains("한글날", "기독탄신일")))
        .andExpect(jsonPath("$[0].date").value("2026-10-09"));
    getJson("/api/admin/holidays?year=2027").andExpect(jsonPath("$[*].name", contains("1월1일")));
    getJson("/api/admin/holidays?year=abc").andExpect(status().isBadRequest());
  }

  private static String policy(String weekdays, String opens, String closes, String cutoff) {
    return """
    {"weekdays":%s,"opens":"%s","closes":"%s","applyCutoff":"%s","useHolidays":true}
    """
        .formatted(weekdays, opens, closes, cutoff);
  }
}
