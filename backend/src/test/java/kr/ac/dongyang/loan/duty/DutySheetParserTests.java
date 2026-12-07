package kr.ac.dongyang.loan.duty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import kr.ac.dongyang.loan.duty.DutySheetParser.Slot;
import org.junit.jupiter.api.Test;

/** 달력 형식 당직표 읽기 (DB 없이 실행) */
class DutySheetParserTests {

  /** 실제 당직표와 같은 모양 (2026년 11월, 1일이 일요일). 이름은 예시 */
  static final String NOVEMBER =
      """
      "","2026년 11월","","","","","","",""
      "","","월","화","수","목","금","",""
      "","1","2","3","4","5","6","7",""
      "","","가나다","나다라","다라마","라마바","마바사","",""
      "","","바사아","사아자","아자차","자차카","차카타","",""
      "","8","9","10","11","12","13","14",""
      "","","가나다, 하하하","","다라마","","마바사","",""
      "","","","사아자","","자차카","","",""
      "","29","30","","","","","",""
      "","","기말고사 준비","","","","","",""
      """;

  @Test
  void 날짜_아래_두_줄을_그날_당직자로_읽는다() {
    Map<LocalDate, List<Slot>> days =
        DutySheetParser.parse(CsvReader.read(NOVEMBER), YearMonth.of(2026, 11)).orElseThrow();

    assertThat(days.get(LocalDate.of(2026, 11, 2)))
        .containsExactly(new Slot("당직 1", "가나다"), new Slot("당직 2", "바사아"));
    assertThat(days.get(LocalDate.of(2026, 11, 9)))
        .containsExactly(new Slot("당직 1", "가나다"), new Slot("당직 1", "하하하"));
    assertThat(days.get(LocalDate.of(2026, 11, 10))).containsExactly(new Slot("당직 2", "사아자"));
    assertThat(days.get(LocalDate.of(2026, 11, 30))).containsExactly(new Slot("당직 1", "기말고사준비"));
    assertThat(days).doesNotContainKey(LocalDate.of(2026, 11, 1));
  }

  @Test
  void 제목이_다른_달이면_탭이_없는_것으로_본다() {
    assertThat(DutySheetParser.parse(CsvReader.read(NOVEMBER), YearMonth.of(2026, 12))).isEmpty();
  }

  @Test
  void 요일과_칸_위치가_맞지_않는_숫자는_날짜로_보지_않아_형식_오류다() {
    // 2026-12-01은 화요일(3번 칸)인데 2번 칸에 있음
    String shifted =
        """
        "","2026년 12월","","","","","","",""
        "","","1","2","3","4","5","",""
        "","","가나다","나다라","","","","",""
        """;

    // 제목은 그 달인데 요일에 맞는 날짜가 없으므로 탭이 없는 것이 아니라 형식이 깨진 것으로 봅니다.
    assertThatThrownBy(() -> DutySheetParser.parse(CsvReader.read(shifted), YearMonth.of(2026, 12)))
        .isInstanceOf(DutySheetParser.InvalidDutySheetException.class);
  }

  @Test
  void CSV_따옴표_안의_쉼표와_줄바꿈을_한_칸으로_읽는다() {
    assertThat(CsvReader.read("\"a,b\",\"c\nd\",\"e\"\"f\"\r\nx,y"))
        .containsExactly(List.of("a,b", "c\nd", "e\"f"), List.of("x", "y"));
  }

  @Test
  void 제목과_요일에_맞는_날짜가_한_주_이상_있어야_당직표로_본다() {
    assertThat(DutySheetParser.titleMonth(CsvReader.read(NOVEMBER)))
        .contains(YearMonth.of(2026, 11));
    assertThat(DutySheetParser.isDutySheet(CsvReader.read(NOVEMBER))).isTrue();
    assertThat(DutySheetParser.isDutySheet(List.of(List.of("이름", "전화번호")))).isFalse();
    assertThat(DutySheetParser.isDutySheet(List.of(List.of("2026년 11월"), List.of("1", "2"))))
        .isFalse();
  }
}
