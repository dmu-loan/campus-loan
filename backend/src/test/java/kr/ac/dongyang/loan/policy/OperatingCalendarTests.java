package kr.ac.dongyang.loan.policy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import org.junit.jupiter.api.Test;

/** 운영 상태·반납 기한 계산 (DB 없이 실행) */
class OperatingCalendarTests {

  // 2026-12-07(월) ~ 2026-12-13(일)
  private static final LocalDate MON = LocalDate.of(2026, 12, 7);
  private static final LocalDate THU = MON.plusDays(3);
  private static final LocalDate FRI = MON.plusDays(4);
  private static final LocalDate SAT = MON.plusDays(5);

  private static OperatingCalendar calendar(List<Closure> closures, List<Holiday> holidays) {
    return new OperatingCalendar(
        "12345", LocalTime.of(9, 0), LocalTime.of(17, 0), LocalTime.of(16, 30), closures, holidays);
  }

  private static final OperatingCalendar WEEKDAYS = calendar(List.of(), List.of());

  @Test
  void 운영_요일의_운영_시간에만_신청을_받는다() {
    assertThat(WEEKDAYS.status(MON.atTime(9, 0)).open()).isTrue();
    assertThat(WEEKDAYS.status(MON.atTime(16, 59)).open()).isTrue();
    assertThat(WEEKDAYS.status(MON.atTime(8, 59)).closedReason())
        .isEqualTo("운영시간이 아닙니다. (운영 시간 09:00~17:00)");
    assertThat(WEEKDAYS.status(MON.atTime(17, 0)).open()).isFalse();
    assertThat(WEEKDAYS.status(SAT.atTime(12, 0)).closedReason()).isEqualTo("운영하지 않는 요일입니다.");
  }

  @Test
  void 대여_중단_기간과_공휴일에는_이유를_알려_준다() {
    OperatingCalendar calendar =
        calendar(
            List.of(new Closure(MON, MON.plusDays(1), "기말고사 준비 기간")),
            List.of(new Holiday(THU, "기독탄신일", LocalDateTime.now())));

    assertThat(calendar.status(MON.plusDays(1).atTime(12, 0)).closedReason())
        .isEqualTo("대여 중단 기간입니다. (기말고사 준비 기간)");
    assertThat(calendar.status(THU.atTime(12, 0)).closedReason()).isEqualTo("공휴일(기독탄신일)입니다.");
    assertThat(calendar.status(MON.plusDays(2).atTime(12, 0)).open()).isTrue();
  }

  @Test
  void 당일_반납은_오늘_운영_종료_시각이다() {
    assertThat(WEEKDAYS.dueAt(ReturnPolicy.SAME_DAY, MON.atTime(10, 0)))
        .contains(MON.atTime(17, 0));
  }

  @Test
  void 다음_운영일_반납은_주말을_건너뛴다() {
    assertThat(WEEKDAYS.dueAt(ReturnPolicy.NEXT_DAY, MON.atTime(10, 0)))
        .contains(MON.plusDays(1).atTime(17, 0));
    assertThat(WEEKDAYS.dueAt(ReturnPolicy.NEXT_DAY, FRI.atTime(15, 0)))
        .contains(MON.plusDays(7).atTime(17, 0));
  }

  @Test
  void 다음_운영일_반납은_공휴일과_대여_중단_기간을_건너뛴다() {
    // 수요일에 빌리면: 목(공휴일) → 금 ~ 다음 주 월(중단 기간) → 다음 주 화요일
    OperatingCalendar calendar =
        calendar(
            List.of(new Closure(FRI, MON.plusDays(7), "임시 휴무")),
            List.of(new Holiday(THU, "기독탄신일", LocalDateTime.now())));

    assertThat(calendar.dueAt(ReturnPolicy.NEXT_DAY, MON.plusDays(2).atTime(10, 0)))
        .contains(MON.plusDays(8).atTime(17, 0));
  }

  @Test
  void 운영일이_없으면_반납_기한을_정할_수_없다() {
    OperatingCalendar calendar =
        calendar(List.of(new Closure(MON, MON.plusYears(2), "장기 휴무")), List.of());

    assertThat(calendar.dueAt(ReturnPolicy.NEXT_DAY, MON.atTime(10, 0))).isEmpty();
  }

  @Test
  void 신청_마감_시각부터는_마감으로_본다() {
    assertThat(WEEKDAYS.isPastApplyCutoff(MON.atTime(16, 29))).isFalse();
    assertThat(WEEKDAYS.isPastApplyCutoff(MON.atTime(16, 30))).isTrue();
  }

  @Test
  void 운영_요일을_숫자_목록으로_돌려준다() {
    assertThat(WEEKDAYS.weekdays()).containsExactly(1, 2, 3, 4, 5);
  }
}
