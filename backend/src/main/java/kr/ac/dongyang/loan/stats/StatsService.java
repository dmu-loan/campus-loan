package kr.ac.dongyang.loan.stats;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.LoanStatus;
import kr.ac.dongyang.loan.stats.dto.StatsResponse;
import kr.ac.dongyang.loan.stats.dto.StatsResponse.Bucket;
import kr.ac.dongyang.loan.stats.dto.StatsResponse.ItemBucket;
import kr.ac.dongyang.loan.stats.dto.StatsResponse.Summary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이용 통계. 승인일 기준으로 대여를 읽어 서버에서 집계합니다.
 *
 * <p>기간을 주지 않으면 오늘까지 최근 30일입니다. 학생회 규모에서는 한 번에 읽는 대여 수가 많지 않습니다.
 */
@Service
public class StatsService {

  static final int DEFAULT_DAYS = 30;

  /** 시간대 구간 [시작 시, 끝 시) */
  private static final int[][] HOUR_RANGES = {{9, 12}, {12, 15}, {15, 18}};

  private static final String OTHER_HOURS = "그 외";

  private final Clock clock;
  private final LoanRepository loans;
  private final ItemRepository items;

  public StatsService(Clock clock, LoanRepository loans, ItemRepository items) {
    this.clock = clock;
    this.loans = loans;
    this.items = items;
  }

  @Transactional(readOnly = true)
  public StatsResponse stats(LocalDate from, LocalDate to, Long itemId, String period) {
    Period unit = Period.parse(period);
    LocalDate end = to != null ? to : LocalDate.now(clock);
    LocalDate start = from != null ? from : end.minusDays(DEFAULT_DAYS - 1);
    if (end.isBefore(start)) {
      throw ApiException.badRequest("조회 기간의 끝 날짜가 시작 날짜보다 빠릅니다.");
    }
    Item filterItem =
        itemId == null
            ? null
            : items.findById(itemId).orElseThrow(() -> ApiException.notFound("없는 물품입니다."));

    List<Loan> found =
        loans.findIssuedBetween(start.atStartOfDay(), end.plusDays(1).atStartOfDay()).stream()
            .filter(l -> filterItem == null || l.getRequest().getItem().getId().equals(itemId))
            .toList();
    LocalDateTime now = LocalDateTime.now(clock);

    return new StatsResponse(
        summary(found, now),
        trend(found, start, end, unit),
        byItem(found, filterItem),
        byWeekday(found),
        byHour(found));
  }

  private static Summary summary(List<Loan> found, LocalDateTime now) {
    List<Loan> returned = found.stream().filter(Loan::isReturned).toList();
    long late = returned.stream().filter(Loan::isLate).count();
    Long averageMinutes =
        returned.isEmpty()
            ? null
            : Math.round(
                returned.stream()
                    .mapToLong(
                        l -> Duration.between(l.getIssuedAt(), l.getReturnedAt()).toMinutes())
                    .average()
                    .orElse(0));
    Double lateRate =
        returned.isEmpty() ? null : Math.round(late * 1000.0 / returned.size()) / 10.0;
    return new Summary(
        found.size(),
        averageMinutes,
        found.stream().filter(l -> !l.isReturned()).count(),
        found.stream().filter(l -> l.status(now) == LoanStatus.AWAITING_SETTLEMENT).count(),
        late,
        lateRate);
  }

  /** 기간 안의 모든 구간 (0건 포함) */
  private static List<Bucket> trend(List<Loan> found, LocalDate start, LocalDate end, Period unit) {
    Map<String, Long> counts = new LinkedHashMap<>();
    for (LocalDate d = unit.bucketStart(start); !d.isAfter(end); d = unit.next(d)) {
      counts.put(unit.label(d), 0L);
    }
    for (Loan loan : found) {
      LocalDate day = loan.getIssuedAt().toLocalDate();
      counts.merge(unit.label(unit.bucketStart(day)), 1L, Long::sum);
    }
    return toBuckets(counts);
  }

  /** 물품별 (0건 포함, 표시 순서). 물품을 골랐으면 그 물품만. 이름이 같아도 물품 ID별로 따로 셉니다. */
  private List<ItemBucket> byItem(List<Loan> found, Item filterItem) {
    Map<Long, String> names = new LinkedHashMap<>();
    if (filterItem != null) {
      names.put(filterItem.getId(), filterItem.getName());
    } else {
      items
          .findByRetiredAtIsNullOrderByDisplayOrderAscIdAsc()
          .forEach(item -> names.put(item.getId(), item.getName()));
      // 숨긴 물품이라도 기간 안에 대여가 있으면 보여 줍니다.
      found.forEach(
          l ->
              names.putIfAbsent(
                  l.getRequest().getItem().getId(), l.getRequest().getItem().getName()));
    }
    Map<Long, Long> counts = count(found, l -> l.getRequest().getItem().getId());
    return names.entrySet().stream()
        .map(e -> new ItemBucket(e.getKey(), e.getValue(), counts.getOrDefault(e.getKey(), 0L)))
        .toList();
  }

  /** 월~일 (0건 포함) */
  private static List<Bucket> byWeekday(List<Loan> found) {
    Map<DayOfWeek, Long> counts = count(found, l -> l.getIssuedAt().getDayOfWeek());
    Map<String, Long> result = new LinkedHashMap<>();
    for (DayOfWeek day : DayOfWeek.values()) {
      result.put(day.getDisplayName(TextStyle.SHORT, Locale.KOREAN), counts.getOrDefault(day, 0L));
    }
    return toBuckets(result);
  }

  /** 09–12시, 12–15시, 15–18시, 그 외 (0건 포함) */
  private static List<Bucket> byHour(List<Loan> found) {
    Map<String, Long> result = new LinkedHashMap<>();
    for (int[] range : HOUR_RANGES) {
      result.put(hourLabel(range), 0L);
    }
    result.put(OTHER_HOURS, 0L);
    for (Loan loan : found) {
      int hour = loan.getIssuedAt().getHour();
      String label = OTHER_HOURS;
      for (int[] range : HOUR_RANGES) {
        if (hour >= range[0] && hour < range[1]) {
          label = hourLabel(range);
        }
      }
      result.merge(label, 1L, Long::sum);
    }
    return toBuckets(result);
  }

  private static String hourLabel(int[] range) {
    return String.format("%02d–%02d시", range[0], range[1]);
  }

  private static <K> Map<K, Long> count(List<Loan> found, Function<Loan, K> key) {
    Map<K, Long> counts = new LinkedHashMap<>();
    found.forEach(l -> counts.merge(key.apply(l), 1L, Long::sum));
    return counts;
  }

  private static List<Bucket> toBuckets(Map<String, Long> counts) {
    return counts.entrySet().stream().map(e -> new Bucket(e.getKey(), e.getValue())).toList();
  }

  /** 추이 단위 */
  enum Period {
    DAY,
    WEEK,
    MONTH;

    static Period parse(String value) {
      if (value == null || value.isBlank()) {
        return DAY;
      }
      return switch (value.strip()) {
        case "day" -> DAY;
        case "week" -> WEEK;
        case "month" -> MONTH;
        default -> throw ApiException.badRequest("period는 day, week, month 중 하나로 보내 주세요.");
      };
    }

    LocalDate bucketStart(LocalDate day) {
      return switch (this) {
        case DAY -> day;
        case WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        case MONTH -> day.withDayOfMonth(1);
      };
    }

    LocalDate next(LocalDate bucketStart) {
      return switch (this) {
        case DAY -> bucketStart.plusDays(1);
        case WEEK -> bucketStart.plusWeeks(1);
        case MONTH -> bucketStart.plusMonths(1);
      };
    }

    String label(LocalDate bucketStart) {
      return this == MONTH ? YearMonth.from(bucketStart).toString() : bucketStart.toString();
    }
  }
}
