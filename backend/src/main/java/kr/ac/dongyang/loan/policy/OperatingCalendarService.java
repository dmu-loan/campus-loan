package kr.ac.dongyang.loan.policy;

import java.time.LocalDate;
import java.util.List;
import kr.ac.dongyang.loan.global.setting.AppSetting;
import kr.ac.dongyang.loan.global.setting.AppSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** DB의 운영 정책·대여 중단 기간·공휴일을 읽어 {@link OperatingCalendar}를 만듭니다. */
@Service
public class OperatingCalendarService {

  /** 다음 운영일 계산에 필요한 만큼만 공휴일을 읽습니다. */
  private static final int HOLIDAY_LOOKAHEAD_DAYS = 400;

  private final OperatingPolicyRepository policies;
  private final ClosureRepository closures;
  private final HolidayRepository holidays;
  private final AppSettingRepository settings;

  public OperatingCalendarService(
      OperatingPolicyRepository policies,
      ClosureRepository closures,
      HolidayRepository holidays,
      AppSettingRepository settings) {
    this.policies = policies;
    this.closures = closures;
    this.holidays = holidays;
    this.settings = settings;
  }

  /** 오늘부터의 운영 달력. 지난 대여 중단 기간과 지난 공휴일은 읽지 않습니다. */
  @Transactional(readOnly = true)
  public OperatingCalendar load(LocalDate today) {
    OperatingPolicy policy =
        policies
            .findById(OperatingPolicy.SINGLETON_ID)
            .orElseThrow(() -> new IllegalStateException("운영 정책(operating_policy id=1)이 없습니다."));
    List<Holiday> upcomingHolidays =
        useHolidays()
            ? holidays.findByDateBetweenOrderByDateAsc(
                today, today.plusDays(HOLIDAY_LOOKAHEAD_DAYS))
            : List.of();
    return new OperatingCalendar(
        policy.getOpenDays(),
        policy.getOpensAt(),
        policy.getClosesAt(),
        policy.getApplyCutoff(),
        closures.findByEndDateGreaterThanEqualOrderByStartDateAsc(today),
        upcomingHolidays);
  }

  /** 공휴일 자동 휴무 설정. 값이 없으면 끈 것으로 봅니다. */
  private boolean useHolidays() {
    return settings
        .findById(AppSetting.USE_HOLIDAYS)
        .map(setting -> Boolean.parseBoolean(setting.getValue()))
        .orElse(false);
  }
}
