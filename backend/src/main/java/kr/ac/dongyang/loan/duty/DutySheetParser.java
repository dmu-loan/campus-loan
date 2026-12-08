package kr.ac.dongyang.loan.duty;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 달력 형식 당직표를 읽습니다.
 *
 * <pre>
 *        |      | 2026년 11월 |     |     ...
 *        |  일  |  월  |  화  | ... |  토
 *        |  1   |  2   |  3   | ... |  7      ← 날짜 칸
 *        |      | 박수호 | 박세은 | ...      ← 당직 1
 *        |      | 김미란 | 정윤지 | ...      ← 당직 2
 * </pre>
 *
 * <p>칸 위치는 요일로 정해집니다 (일요일 = 1번 칸 ~ 토요일 = 7번 칸). 날짜 아래 두 줄이 그날 당직자이며, 한 칸에 여러 명을 쉼표·슬래시 등으로 적어도 됩니다.
 * 0번 칸에 구분(예: 오전)이 적혀 있으면 그것을, 없으면 "당직 1"·"당직 2"를 구분으로 씁니다.
 */
final class DutySheetParser {

  static final int NAME_ROWS = 2;

  /** 당직표로 인정할 최소 날짜 칸 수 (한 주) */
  static final int MIN_DATE_CELLS = 7;

  private static final Pattern TITLE = Pattern.compile("(\\d{4})년(\\d{1,2})월");

  private DutySheetParser() {}

  record Slot(String label, String name) {}

  /** 그 달 탭은 있지만(제목이 그 달) 당직표 형식이 깨졌을 때 */
  static class InvalidDutySheetException extends RuntimeException {
    InvalidDutySheetException(YearMonth month) {
      super(month + " 탭의 형식이 당직표가 아닙니다.");
    }
  }

  /**
   * @return 날짜별 당직 (날짜 순). 제목이 없거나 다른 달이면 빈 값 (해당 달 탭이 없어서 Google이 첫 번째 탭을 준 경우)
   * @throws InvalidDutySheetException 제목은 그 달인데 요일에 맞는 날짜 칸이 한 주보다 적을 때 (연결 후 형식이 바뀐 경우)
   */
  static Optional<Map<LocalDate, List<Slot>>> parse(List<List<String>> grid, YearMonth month) {
    if (!titleMonth(grid).filter(month::equals).isPresent()) {
      return Optional.empty();
    }
    if (!isDutySheet(grid)) {
      throw new InvalidDutySheetException(month);
    }
    Map<LocalDate, List<Slot>> days = new TreeMap<>();
    for (int row = 0; row < grid.size(); row++) {
      for (int col = 1; col <= 7; col++) {
        Optional<LocalDate> date = dateAt(grid, row, col, month);
        if (date.isEmpty()) {
          continue;
        }
        List<Slot> slots = new ArrayList<>();
        for (int offset = 1; offset <= NAME_ROWS; offset++) {
          String label = cell(grid, row + offset, 0);
          if (label.isEmpty() || label.chars().allMatch(Character::isDigit)) {
            label = "당직 " + offset;
          }
          for (String name : splitNames(cell(grid, row + offset, col))) {
            slots.add(new Slot(label, name));
          }
        }
        if (!slots.isEmpty()) {
          days.put(date.get(), List.copyOf(slots));
        }
      }
    }
    return Optional.of(days);
  }

  /** 처음 네 줄에서 "2026년 11월" 같은 제목을 찾아 그 달을 돌려줍니다. */
  static Optional<YearMonth> titleMonth(List<List<String>> grid) {
    return grid.stream()
        .limit(4)
        .flatMap(List::stream)
        .map(c -> TITLE.matcher(compact(c)))
        .filter(Matcher::matches)
        .filter(m -> Integer.parseInt(m.group(2)) >= 1 && Integer.parseInt(m.group(2)) <= 12)
        .map(m -> YearMonth.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))))
        .findFirst();
  }

  /**
   * 당직표 형식인지 확인합니다: 제목(예: 2026년 11월)이 있고, 그 달의 날짜가 요일 칸에 맞게 한 주 이상 있어야 합니다.
   *
   * <p>이름은 아직 비어 있어도 됩니다.
   */
  static boolean isDutySheet(List<List<String>> grid) {
    Optional<YearMonth> month = titleMonth(grid);
    if (month.isEmpty()) {
      return false;
    }
    int dates = 0;
    for (int row = 0; row < grid.size(); row++) {
      for (int col = 1; col <= 7; col++) {
        if (dateAt(grid, row, col, month.get()).isPresent()) {
          dates++;
        }
      }
    }
    return dates >= MIN_DATE_CELLS;
  }

  /** 이름 비교용: 유니코드 정규화 후 공백 제거 */
  static String compact(String value) {
    return Normalizer.normalize(value, Normalizer.Form.NFKC)
        .replaceAll("[\\s\\p{Z}\\u200B\\uFEFF]+", "");
  }

  /** 칸이 이 달의 날짜이고, 그 날짜의 요일이 칸 위치와 맞을 때만 날짜로 봅니다. */
  private static Optional<LocalDate> dateAt(
      List<List<String>> grid, int row, int col, YearMonth month) {
    String value = cell(grid, row, col);
    if (!value.matches("\\d{1,2}")) {
      return Optional.empty();
    }
    int day = Integer.parseInt(value);
    if (day < 1 || day > month.lengthOfMonth()) {
      return Optional.empty();
    }
    LocalDate date = month.atDay(day);
    return columnOf(date.getDayOfWeek()) == col ? Optional.of(date) : Optional.empty();
  }

  private static int columnOf(DayOfWeek dayOfWeek) {
    return 1 + dayOfWeek.getValue() % 7;
  }

  private static Set<String> splitNames(String value) {
    Set<String> names = new LinkedHashSet<>();
    for (String part : value.split("[,，/·\\n]+")) {
      String name = compact(part);
      if (!name.isEmpty()) {
        names.add(name);
      }
    }
    return names;
  }

  private static String cell(List<List<String>> grid, int row, int col) {
    return row < grid.size() && col < grid.get(row).size() ? grid.get(row).get(col).strip() : "";
  }
}
