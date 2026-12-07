package kr.ac.dongyang.loan.policy;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import kr.ac.dongyang.loan.item.ReturnPolicy;

/**
 * 운영 요일·시간, 대여 중단 기간, 공휴일로 "지금 신청을 받는지"와 "반납 기한"을 계산합니다.
 *
 * <p>DB를 읽지 않는 순수 계산 클래스입니다. 필요한 값은 {@link OperatingCalendarService}가 모아서 만듭니다.
 */
public final class OperatingCalendar {

  /** 다음 운영일을 찾을 때 최대 며칠 뒤까지 볼지 (휴무가 아주 길어도 무한히 찾지 않도록) */
  private static final int MAX_SEARCH_DAYS = 366;

  private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

  private final Set<DayOfWeek> openDays;
  private final LocalTime opensAt;
  private final LocalTime closesAt;
  private final LocalTime applyCutoff;
  private final List<Closure> closures;
  private final Map<LocalDate, String> holidays;

  /**
   * @param openDays 운영 요일 숫자를 이어 붙인 문자열 (월=1 ~ 일=7, 예: "12345")
   * @param closures 대여 중단 기간 (시작일·종료일 포함)
   * @param holidays 휴무로 볼 공휴일. 공휴일 자동 휴무를 껐으면 빈 목록
   */
  public OperatingCalendar(
      String openDays,
      LocalTime opensAt,
      LocalTime closesAt,
      LocalTime applyCutoff,
      List<Closure> closures,
      List<Holiday> holidays) {
    this.openDays = parseDays(openDays);
    this.opensAt = opensAt;
    this.closesAt = closesAt;
    this.applyCutoff = applyCutoff;
    this.closures = List.copyOf(closures);
    this.holidays =
        holidays.stream()
            .collect(Collectors.toUnmodifiableMap(Holiday::getDate, Holiday::getName, (a, b) -> a));
  }

  /** 그날 대여를 쉬는 이유. 운영하는 날이면 빈 값 */
  public Optional<String> dayOffReason(LocalDate date) {
    for (Closure closure : closures) {
      if (!date.isBefore(closure.getStartDate()) && !date.isAfter(closure.getEndDate())) {
        return Optional.of("대여 중단 기간입니다. (" + closure.getReason() + ")");
      }
    }
    String holiday = holidays.get(date);
    if (holiday != null) {
      return Optional.of("공휴일(" + holiday + ")입니다.");
    }
    if (!openDays.contains(date.getDayOfWeek())) {
      return Optional.of("운영하지 않는 요일입니다.");
    }
    return Optional.empty();
  }

  public boolean isOpenDay(LocalDate date) {
    return dayOffReason(date).isEmpty();
  }

  /** 지금 신청을 받는지. 운영하는 날의 운영 시작~종료 시각 사이(종료 시각 미포함)에만 받습니다. */
  public OpenStatus status(LocalDateTime now) {
    Optional<String> dayOff = dayOffReason(now.toLocalDate());
    if (dayOff.isPresent()) {
      return OpenStatus.closed(dayOff.get());
    }
    LocalTime time = now.toLocalTime();
    if (time.isBefore(opensAt) || !time.isBefore(closesAt)) {
      return OpenStatus.closed(
          "운영시간이 아닙니다. (운영 시간 "
              + opensAt.format(HOUR_MINUTE)
              + "~"
              + closesAt.format(HOUR_MINUTE)
              + ")");
    }
    return OpenStatus.OPEN;
  }

  /** 신청 마감 시각이 지났는지. 지나면 당일 반납 물품은 신청할 수 없습니다. */
  public boolean isPastApplyCutoff(LocalDateTime now) {
    return !now.toLocalTime().isBefore(applyCutoff);
  }

  /**
   * 지금 승인하면 정해질 반납 기한.
   *
   * <ul>
   *   <li>당일 반납: 오늘 운영 종료 시각
   *   <li>다음 운영일 반납: 내일부터 휴무일을 건너뛴 첫 운영일의 운영 종료 시각
   * </ul>
   *
   * @return 1년 안에 운영일이 없으면 빈 값
   */
  public Optional<LocalDateTime> dueAt(ReturnPolicy returnPolicy, LocalDateTime now) {
    LocalDate today = now.toLocalDate();
    if (returnPolicy == ReturnPolicy.SAME_DAY) {
      return Optional.of(today.atTime(closesAt));
    }
    for (int i = 1; i <= MAX_SEARCH_DAYS; i++) {
      LocalDate day = today.plusDays(i);
      if (isOpenDay(day)) {
        return Optional.of(day.atTime(closesAt));
      }
    }
    return Optional.empty();
  }

  /** 운영 요일을 숫자 목록으로 (월=1 ~ 일=7) */
  public List<Integer> weekdays() {
    return openDays.stream().map(DayOfWeek::getValue).sorted().toList();
  }

  public LocalTime opensAt() {
    return opensAt;
  }

  public LocalTime closesAt() {
    return closesAt;
  }

  public LocalTime applyCutoff() {
    return applyCutoff;
  }

  public String applyCutoffLabel() {
    return applyCutoff.format(HOUR_MINUTE);
  }

  public List<Closure> closures() {
    return closures;
  }

  private static Set<DayOfWeek> parseDays(String openDays) {
    Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
    for (char c : openDays.toCharArray()) {
      days.add(DayOfWeek.of(c - '0'));
    }
    return days;
  }

  /** 지금 신청을 받는지와, 받지 않는다면 그 이유 */
  public record OpenStatus(boolean open, String closedReason) {

    static final OpenStatus OPEN = new OpenStatus(true, null);

    static OpenStatus closed(String reason) {
      return new OpenStatus(false, reason);
    }
  }
}
