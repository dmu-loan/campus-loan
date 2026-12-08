package kr.ac.dongyang.loan.policy;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * 공공데이터포털 특일 정보 API(getRestDeInfo) JSON 응답을 읽습니다.
 *
 * <p>응답의 {@code items.item}은 여러 건이면 배열, 한 건이면 객체, 없으면 빈 문자열입니다. 같은 날짜가 두 번 나오면 이름을 이어 붙입니다.
 *
 * <p>잘못된 응답으로 저장된 공휴일을 지우지 않도록, 형식이 조금이라도 이상하면 예외를 던집니다: 결과 코드가 00이 아님, body·totalCount 없음, 받은 건수가
 * totalCount와 다름(잘린 응답), 공휴일 여부가 Y/N이 아님, 날짜가 없거나 요청한 해가 아님, 공휴일 이름 없음.
 */
final class HolidayApiParser {

  private static final DateTimeFormatter LOCDATE = DateTimeFormatter.BASIC_ISO_DATE;

  private HolidayApiParser() {}

  record ParsedHoliday(LocalDate date, String name) {}

  /**
   * @param year 요청한 해. 다른 해의 날짜가 섞이면 잘못된 응답으로 봅니다.
   * @throws IllegalStateException 결과 코드가 정상(00)이 아니거나 형식이 다를 때
   */
  static List<ParsedHoliday> parse(JsonNode root, int year) {
    JsonNode response = root.path("response");
    String resultCode = response.path("header").path("resultCode").asString("");
    if (!"00".equals(resultCode)) {
      throw new IllegalStateException(
          "공휴일 API 오류: "
              + resultCode
              + " "
              + response.path("header").path("resultMsg").asString(""));
    }
    JsonNode body = response.path("body");
    if (!body.isObject() || !body.path("totalCount").canConvertToInt()) {
      throw new IllegalStateException("공휴일 API 응답에 body·totalCount가 없습니다.");
    }
    JsonNode item = body.path("items").path("item");
    List<JsonNode> rows = new ArrayList<>();
    if (item.isArray()) {
      item.forEach(rows::add);
    } else if (item.isObject()) {
      rows.add(item);
    }
    int totalCount = body.path("totalCount").asInt();
    if (rows.size() != totalCount) {
      throw new IllegalStateException("공휴일 API 응답이 잘렸습니다: " + rows.size() + "/" + totalCount + "건");
    }
    Map<LocalDate, String> byDate = new LinkedHashMap<>();
    for (JsonNode row : rows) {
      // Y(공휴일)·N(공휴일 아닌 기념일)만 정상입니다. 값이 없거나 다르면 공휴일이 빠진 채 저장될 수 있어 예외로 봅니다.
      String isHoliday = row.path("isHoliday").asString("");
      if ("N".equals(isHoliday)) {
        continue;
      }
      if (!"Y".equals(isHoliday)) {
        throw new IllegalStateException(
            "공휴일 API 응답의 공휴일 여부(isHoliday)가 Y/N이 아닙니다: " + row.path("isHoliday"));
      }
      LocalDate date;
      try {
        date = LocalDate.parse(row.path("locdate").asString(""), LOCDATE);
      } catch (DateTimeParseException e) {
        throw new IllegalStateException("공휴일 API 응답의 날짜 형식이 다릅니다: " + row.path("locdate"));
      }
      if (date.getYear() != year) {
        throw new IllegalStateException("공휴일 API 응답에 " + year + "년이 아닌 날짜가 있습니다: " + date);
      }
      String name = row.path("dateName").asString("").strip();
      if (name.isEmpty()) {
        throw new IllegalStateException("공휴일 API 응답에 이름이 없는 공휴일이 있습니다: " + date);
      }
      byDate.merge(date, name, (a, b) -> a.equals(b) ? a : a + "·" + b);
    }
    return byDate.entrySet().stream()
        .map(e -> new ParsedHoliday(e.getKey(), e.getValue()))
        .toList();
  }
}
