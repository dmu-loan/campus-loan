package kr.ac.dongyang.loan.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.dongyang.loan.TestcontainersConfiguration;
import kr.ac.dongyang.loan.policy.HolidayApiParser.ParsedHoliday;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 공휴일 API 응답 읽기와 연도별 저장값 교체 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class HolidaySyncTests {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired HolidaySyncService syncService;
  @Autowired HolidayRepository holidayRepository;

  @Test
  void 여러_건_응답에서_공휴일만_읽고_같은_날짜는_이름을_합친다() {
    String body =
        """
        {"response":{"header":{"resultCode":"00","resultMsg":"NORMAL SERVICE."},
         "body":{"items":{"item":[
           {"dateKind":"01","dateName":"1월1일","isHoliday":"Y","locdate":20260101,"seq":1},
           {"dateKind":"01","dateName":"설날","isHoliday":"Y","locdate":20260217,"seq":1},
           {"dateKind":"01","dateName":"대체공휴일","isHoliday":"Y","locdate":20260217,"seq":2},
           {"dateKind":"02","dateName":"식목일","isHoliday":"N","locdate":20260405,"seq":1}
         ]},"numOfRows":100,"pageNo":1,"totalCount":4}}}
        """;

    assertThat(HolidayApiParser.parse(JSON.readTree(body), 2026))
        .containsExactly(
            new ParsedHoliday(LocalDate.of(2026, 1, 1), "1월1일"),
            new ParsedHoliday(LocalDate.of(2026, 2, 17), "설날·대체공휴일"));
  }

  @Test
  void 한_건이면_객체이고_없으면_빈_문자열이다() {
    String one =
        """
        {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":
          {"dateName":"기독탄신일","isHoliday":"Y","locdate":20261225}},"totalCount":1}}}
        """;
    String none =
        """
        {"response":{"header":{"resultCode":"00"},"body":{"items":"","totalCount":0}}}
        """;

    assertThat(HolidayApiParser.parse(JSON.readTree(one), 2026))
        .containsExactly(new ParsedHoliday(LocalDate.of(2026, 12, 25), "기독탄신일"));
    assertThat(HolidayApiParser.parse(JSON.readTree(none), 2026)).isEmpty();
  }

  @Test
  void 결과_코드가_정상이_아니면_예외() {
    String error =
        """
        {"response":{"header":{"resultCode":"30","resultMsg":"SERVICE_KEY_IS_NOT_REGISTERED_ERROR"}}}
        """;

    assertThatThrownBy(() -> HolidayApiParser.parse(JSON.readTree(error), 2026))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("30");
  }

  @Test
  void 받아_온_해의_공휴일만_통째로_바꾼다() {
    LocalDateTime now = LocalDateTime.of(2026, 1, 1, 4, 0);
    holidayRepository.save(new Holiday(LocalDate.of(2026, 5, 5), "옛 값", now));
    holidayRepository.save(new Holiday(LocalDate.of(2027, 1, 1), "내년", now));

    syncService.replaceYear(
        2026,
        List.of(
            new ParsedHoliday(LocalDate.of(2026, 5, 5), "어린이날"),
            new ParsedHoliday(LocalDate.of(2026, 12, 25), "기독탄신일")));

    assertThat(holidayRepository.findAll())
        .extracting(Holiday::getName)
        .containsExactlyInAnyOrder("어린이날", "기독탄신일", "내년");
  }

  @Test
  void 잘리거나_형식이_다른_응답은_예외라_기존_값을_지우지_않는다() {
    String truncated =
        """
        {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":
          {"dateName":"기독탄신일","isHoliday":"Y","locdate":20261225}},"totalCount":15}}}
        """;
    String noBody =
        """
        {"response":{"header":{"resultCode":"00"}}}
        """;
    String otherYear =
        """
        {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":
          {"dateName":"1월1일","isHoliday":"Y","locdate":20270101}},"totalCount":1}}}
        """;
    String noName =
        """
        {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":
          {"dateName":" ","isHoliday":"Y","locdate":20261225}},"totalCount":1}}}
        """;
    String missingFlag =
        """
        {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":[
          {"dateName":"1월1일","isHoliday":"Y","locdate":20260101},
          {"dateName":"설날","locdate":20260217}]},"totalCount":2}}}
        """;
    String wrongFlag =
        """
        {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":
          {"dateName":"기독탄신일","isHoliday":"y","locdate":20261225}},"totalCount":1}}}
        """;

    for (String body : List.of(truncated, noBody, otherYear, noName, missingFlag, wrongFlag)) {
      assertThatThrownBy(() -> HolidayApiParser.parse(JSON.readTree(body), 2026))
          .isInstanceOf(IllegalStateException.class);
    }
  }

  @Test
  void 정상_응답이라도_목록이_비어_있으면_기존_값을_유지한다() {
    LocalDateTime now = LocalDateTime.of(2026, 1, 1, 4, 0);
    holidayRepository.save(new Holiday(LocalDate.of(2027, 1, 1), "1월1일", now));

    assertThat(syncService.replaceYear(2027, List.of())).isFalse();

    assertThat(holidayRepository.findAll()).extracting(Holiday::getName).containsExactly("1월1일");
  }
}
