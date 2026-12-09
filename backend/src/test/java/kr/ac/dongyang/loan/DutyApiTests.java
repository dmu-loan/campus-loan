package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import kr.ac.dongyang.loan.duty.DutySheetFetcher;
import kr.ac.dongyang.loan.global.setting.AppSetting;
import kr.ac.dongyang.loan.global.setting.AppSettingService;
import kr.ac.dongyang.loan.staff.Staff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 당직표 연동: 오늘 당직(학생), 월별 당직표·시트 연결(관리자) */
@Import(DutyApiTests.FakeSheets.class)
class DutyApiTests extends AdminApiTestSupport {

  static final String SHEET_ID = "1AbCdEfGhIjKlMnOpQrStUvWxYz0123456789";

  static final String NOVEMBER =
      """
      "","2026년 11월","","","","","","",""
      "","1","2","3","4","5","6","7",""
      "","","담당 임원 A","","","","","",""
      "","","외부인, 담당임원B","","","","","",""
      "","29","30","","","","","",""
      "","","기말고사 준비","","","","","",""
      """;

  @Autowired FakeSheetFetcher sheets;
  @Autowired AppSettingService settings;

  Staff b;

  @BeforeEach
  void setUp() {
    clock.set(LocalDateTime.of(2026, 11, 2, 10, 0)); // 월요일
    sheets.tabs.clear();
    sheets.calls.clear();
    sheets.tabs.put(SHEET_ID + "|11월", NOVEMBER);
    b = staffRepository.save(new Staff("담당 임원B", null, "01022223333"));
  }

  @Test
  void 시트를_연결하지_않았으면_오류_없이_빈_목록이다() throws Exception {
    mvc.perform(MockMvcRequestBuilders.get("/api/duty/today"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.date").value("2026-11-02"))
        .andExpect(jsonPath("$.slots.length()").value(0));
    getJson("/api/admin/duty")
        .andExpect(jsonPath("$.month").value("2026-11"))
        .andExpect(jsonPath("$.sheetConnected").value(false))
        .andExpect(jsonPath("$.monthAvailable").value(false))
        .andExpect(jsonPath("$.days.length()").value(0));
  }

  @Test
  void 오늘_당직은_임원과_이름이_같은_사람의_번호만_이름_없이_준다() throws Exception {
    settings.put(AppSetting.DUTY_SHEET_ID, SHEET_ID);

    mvc.perform(MockMvcRequestBuilders.get("/api/duty/today"))
        .andExpect(jsonPath("$.slots[*].label", contains("당직자 A", "당직자 B")))
        .andExpect(jsonPath("$.slots[*].phone", contains("01012345678", "01022223333")))
        .andExpect(jsonPath("$.slots[0].name").doesNotExist());
  }

  @Test
  void 월별_당직표는_임원과_연결하고_휴무_표시는_뺀다() throws Exception {
    settings.put(AppSetting.DUTY_SHEET_ID, SHEET_ID);

    getJson("/api/admin/duty?month=2026-11")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sheetConnected").value(true))
        .andExpect(jsonPath("$.monthAvailable").value(true))
        .andExpect(jsonPath("$.days[*].date", contains("2026-11-02")))
        .andExpect(jsonPath("$.days[0].slots[*].name", contains("담당임원A", "외부인", "담당임원B")))
        .andExpect(jsonPath("$.days[0].slots[0].staffId").value(staff.getId()))
        .andExpect(jsonPath("$.days[0].slots[1].staffId").isEmpty())
        .andExpect(jsonPath("$.days[0].slots[2].label").value("당직 2"));
    // 12월 탭이 없으면 Google이 첫 탭(11월)을 주므로, 시트는 연결돼 있지만 그 달은 없음
    getJson("/api/admin/duty?month=2026-12")
        .andExpect(jsonPath("$.sheetConnected").value(true))
        .andExpect(jsonPath("$.monthAvailable").value(false))
        .andExpect(jsonPath("$.days.length()").value(0));
    getJson("/api/admin/duty?month=2026-13").andExpect(status().isBadRequest());
  }

  @Test
  void 연결된_시트를_읽을_수_없으면_관리자에게는_409_학생에게는_빈_목록() throws Exception {
    settings.put(AppSetting.DUTY_SHEET_ID, "1PrivateSheetIdThatCannotBeRead000");

    getJson("/api/admin/duty")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("연결된 당직표를 읽을 수 없습니다. 시트 공개 설정과 형식을 확인해 주세요."));
    mvc.perform(MockMvcRequestBuilders.get("/api/duty/today"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.slots.length()").value(0));
  }

  @Test
  void 시트를_읽지_못했으면_잠시_다시_요청하지_않는다() throws Exception {
    // 실패 결과도 시트별로 잠시 캐시하므로, 다른 테스트와 겹치지 않게 별도 시트를 씁니다.
    String unreadable = "1UnreadableSheetCachedFailure0000000";
    settings.put(AppSetting.DUTY_SHEET_ID, unreadable);

    for (int i = 0; i < 3; i++) {
      mvc.perform(MockMvcRequestBuilders.get("/api/duty/today"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.slots.length()").value(0));
    }
    getJson("/api/admin/duty").andExpect(status().isConflict());

    assertThat(sheets.calls.get(unreadable)).isEqualTo(1);
  }

  @Test
  void 시트_연결은_주소에서_문서_ID를_꺼내_읽어_본_뒤_저장한다() throws Exception {
    putJson(
            "/api/admin/duty/source",
            "{\"sheet\":\"https://docs.google.com/spreadsheets/d/" + SHEET_ID + "/edit#gid=0\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sheetConnected").value(true));
    getJson("/api/admin/duty").andExpect(jsonPath("$.days.length()").value(1));

    putJson("/api/admin/duty/source", "{\"sheet\":\"https://example.com/abc\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Google Sheets 공유 주소나 문서 ID 형식이 아닙니다."));
    putJson("/api/admin/duty/source", "{\"sheet\":\"1PrivateSheetIdThatCannotBeRead000\"}")
        .andExpect(status().isConflict());
    putJson("/api/admin/duty/source", "{\"sheet\":\"\"}").andExpect(status().isBadRequest());
  }

  @Test
  void 읽을_수_있어도_당직표_형식이_아니면_연결하지_않는다() throws Exception {
    String other = "1OtherPublicSheetNotADutyRoster000000";
    sheets.tabs.put(other + "|11월", "\"이름\",\"전화번호\"\n\"홍길동\",\"01012345678\"\n");

    putJson("/api/admin/duty/source", "{\"sheet\":\"" + other + "\"}")
        .andExpect(status().isConflict())
        .andExpect(
            jsonPath("$.message")
                .value("당직표 형식이 아닙니다. 탭 제목(예: 2026년 11월)과 일~토 달력 칸에 날짜가 있는지 확인해 주세요."));
    getJson("/api/admin/duty").andExpect(jsonPath("$.sheetConnected").value(false));
  }

  @Test
  void 연결_후_그_달_탭의_형식이_깨지면_관리자에게는_409_학생에게는_빈_목록() throws Exception {
    // 조회 결과는 시트별로 잠시 캐시하므로, 다른 테스트와 겹치지 않게 별도 시트를 씁니다.
    String broken = "1BrokenDutySheetAfterConnect000000000";
    settings.put(AppSetting.DUTY_SHEET_ID, broken);
    // 제목은 그대로인데 날짜 칸을 지운 경우
    sheets.tabs.put(
        broken + "|11월",
        """
        "","2026년 11월","","","","","","",""
        "","","담당 임원 A","","","","","",""
        """);

    getJson("/api/admin/duty?month=2026-11")
        .andExpect(status().isConflict())
        .andExpect(
            jsonPath("$.message")
                .value("당직표 형식이 아닙니다. 탭 제목(예: 2026년 11월)과 일~토 달력 칸에 날짜가 있는지 확인해 주세요."));
    mvc.perform(MockMvcRequestBuilders.get("/api/duty/today"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.slots.length()").value(0));
  }

  @Test
  void 그_달_탭이_있고_이름만_비어_있으면_빈_당직표로_본다() throws Exception {
    String empty = "1EmptyDutySheetWithoutNames0000000000";
    settings.put(AppSetting.DUTY_SHEET_ID, empty);
    sheets.tabs.put(
        empty + "|11월",
        """
        "","2026년 11월","","","","","","",""
        "","1","2","3","4","5","6","7",""
        "","","","","","","","",""
        """);

    getJson("/api/admin/duty?month=2026-11")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.monthAvailable").value(true))
        .andExpect(jsonPath("$.days.length()").value(0));
  }

  /** 시트 ID|탭 이름 → CSV. 없는 시트는 읽을 수 없음, 없는 탭은 첫 탭(11월)을 돌려줌 (Google과 같음) */
  static class FakeSheetFetcher implements DutySheetFetcher {
    final Map<String, String> tabs = new HashMap<>();
    final Map<String, Integer> calls = new HashMap<>();

    @Override
    public String fetchCsv(String sheetId, String tab) {
      calls.merge(sheetId, 1, Integer::sum);
      String csv = tabs.get(sheetId + "|" + tab);
      if (csv != null) {
        return csv;
      }
      String first = tabs.get(sheetId + "|11월");
      if (first == null) {
        throw new SheetUnavailableException("비공개");
      }
      return first;
    }
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class FakeSheets {
    @Bean
    @Primary
    FakeSheetFetcher fakeSheetFetcher() {
      return new FakeSheetFetcher();
    }
  }
}
