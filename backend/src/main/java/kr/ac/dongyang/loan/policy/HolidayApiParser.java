package kr.ac.dongyang.loan.policy;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * 공공데이터포털 특일 정보 API(getRestDeInfo) JSON 응답을 읽습니다.
 *
 * <p>응답의 {@code items.item}은 여러 건이면 배열, 한 건이면 객체, 없으면 빈 문자열입니다. 같은 날짜가 두 번 나오면 이름을 이어 붙입니다.
 */
final class HolidayApiParser {

  private static final DateTimeFormatter LOCDATE = DateTimeFormatter.BASIC_ISO_DATE;

  private HolidayApiParser() {}

  record ParsedHoliday(LocalDate date, String name) {}

  /**
   * @throws IllegalStateException 결과 코드가 정상(00)이 아니거나 형식이 다를 때
   */
  static List<ParsedHoliday> parse(JsonNode root) {
    JsonNode response = root.path("response");
    String resultCode = response.path("header").path("resultCode").asString("");
    if (!"00".equals(resultCode)) {
      throw new IllegalStateException(
          "공휴일 API 오류: "
              + resultCode
              + " "
              + response.path("header").path("resultMsg").asString(""));
    }
    JsonNode item = response.path("body").path("items").path("item");
    List<JsonNode> rows = new ArrayList<>();
    if (item.isArray()) {
      item.forEach(rows::add);
    } else if (item.isObject()) {
      rows.add(item);
    }
    Map<LocalDate, String> byDate = new LinkedHashMap<>();
    for (JsonNode row : rows) {
      if (!"Y".equals(row.path("isHoliday").asString(""))) {
        continue;
      }
      LocalDate date = LocalDate.parse(row.path("locdate").asString(), LOCDATE);
      String name = row.path("dateName").asString("").strip();
      byDate.merge(date, name, (a, b) -> a.equals(b) ? a : a + "·" + b);
    }
    return byDate.entrySet().stream()
        .map(e -> new ParsedHoliday(e.getKey(), e.getValue()))
        .toList();
  }
}
