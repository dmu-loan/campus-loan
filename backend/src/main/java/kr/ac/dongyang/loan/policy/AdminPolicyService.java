package kr.ac.dongyang.loan.policy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.global.setting.AppSetting;
import kr.ac.dongyang.loan.global.setting.AppSettingService;
import kr.ac.dongyang.loan.policy.dto.ClosureRequest;
import kr.ac.dongyang.loan.policy.dto.ClosureResponse;
import kr.ac.dongyang.loan.policy.dto.HolidayResponse;
import kr.ac.dongyang.loan.policy.dto.PolicySettingsRequest;
import kr.ac.dongyang.loan.policy.dto.PolicySettingsResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 운영 정책·대여 중단 기간·공휴일.
 *
 * <p>바꾼 값은 새로 승인하는 대여부터 적용되고, 이미 승인된 대여의 반납 기한은 그대로입니다.
 */
@Service
public class AdminPolicyService {

  private final Clock clock;
  private final OperatingPolicyRepository policies;
  private final ClosureRepository closures;
  private final HolidayRepository holidays;
  private final AppSettingService settings;
  private final AuditService audit;

  public AdminPolicyService(
      Clock clock,
      OperatingPolicyRepository policies,
      ClosureRepository closures,
      HolidayRepository holidays,
      AppSettingService settings,
      AuditService audit) {
    this.clock = clock;
    this.policies = policies;
    this.closures = closures;
    this.holidays = holidays;
    this.settings = settings;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public PolicySettingsResponse policy() {
    return toResponse(load());
  }

  @Transactional
  public PolicySettingsResponse updatePolicy(PolicySettingsRequest body, AdminPrincipal admin) {
    List<Integer> weekdays = body.weekdays();
    if (new HashSet<>(weekdays).size() != weekdays.size()) {
      throw ApiException.badRequest("운영 요일이 중복되었습니다.");
    }
    LocalTime opens = body.opens();
    LocalTime closes = body.closes();
    LocalTime cutoff = body.applyCutoff();
    if (!opens.isBefore(closes)) {
      throw ApiException.badRequest("운영 시작 시각은 종료 시각보다 빨라야 합니다.");
    }
    if (cutoff.isBefore(opens) || cutoff.isAfter(closes)) {
      throw ApiException.badRequest("신청 마감 시각은 운영 시작~종료 시각 사이여야 합니다.");
    }
    String openDays = weekdays.stream().sorted().map(String::valueOf).collect(Collectors.joining());
    OperatingPolicy policy = load();
    policy.update(openDays, opens, closes, cutoff);
    settings.put(AppSetting.USE_HOLIDAYS, String.valueOf(body.useHolidays()));
    PolicySettingsResponse saved = toResponse(policy);
    audit.record(
        admin,
        AuditAction.POLICY_UPDATE,
        "운영 정책 변경: 요일 "
            + saved.weekdays()
            + ", "
            + opens
            + "~"
            + closes
            + ", 신청 마감 "
            + cutoff
            + ", 공휴일 휴무 "
            + (saved.useHolidays() ? "켬" : "끔"));
    return saved;
  }

  /** 시작일 순. includePast가 아니면 오늘 이후 끝나는 기간만 */
  @Transactional(readOnly = true)
  public List<ClosureResponse> closures(boolean includePast) {
    List<Closure> found =
        includePast
            ? closures.findAllByOrderByStartDateAsc()
            : closures.findByEndDateGreaterThanEqualOrderByStartDateAsc(LocalDate.now(clock));
    return found.stream().map(ClosureResponse::from).toList();
  }

  @Transactional
  public ClosureResponse addClosure(ClosureRequest body, AdminPrincipal admin) {
    if (body.endsOn().isBefore(body.startsOn())) {
      throw ApiException.badRequest("종료일은 시작일과 같거나 뒤여야 합니다.");
    }
    Closure closure =
        closures.save(new Closure(body.startsOn(), body.endsOn(), body.reason().strip()));
    audit.record(
        admin,
        AuditAction.CLOSURE_CREATE,
        "대여 중단 기간 추가: "
            + closure.getStartDate()
            + "~"
            + closure.getEndDate()
            + " ("
            + closure.getReason()
            + ")");
    return ClosureResponse.from(closure);
  }

  @Transactional
  public void deleteClosure(Long id, AdminPrincipal admin) {
    Closure closure =
        closures.findById(id).orElseThrow(() -> ApiException.notFound("없는 대여 중단 기간입니다."));
    closures.delete(closure);
    audit.record(
        admin,
        AuditAction.CLOSURE_DELETE,
        "대여 중단 기간 삭제: "
            + closure.getStartDate()
            + "~"
            + closure.getEndDate()
            + " ("
            + closure.getReason()
            + ")");
  }

  /** 저장된 공휴일 (날짜 순). 공휴일 휴무를 꺼도 목록은 보여 줍니다. */
  @Transactional(readOnly = true)
  public List<HolidayResponse> holidays(Integer year) {
    int y = year == null ? LocalDate.now(clock).getYear() : year;
    if (y < 2000 || y > 2100) {
      throw ApiException.badRequest("연도를 다시 확인해 주세요.");
    }
    return holidays
        .findByDateBetweenOrderByDateAsc(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31))
        .stream()
        .map(HolidayResponse::from)
        .toList();
  }

  private OperatingPolicy load() {
    return policies
        .findById(OperatingPolicy.SINGLETON_ID)
        .orElseThrow(() -> new IllegalStateException("운영 정책(operating_policy id=1)이 없습니다."));
  }

  private PolicySettingsResponse toResponse(OperatingPolicy policy) {
    List<Integer> weekdays = policy.getOpenDays().chars().map(c -> c - '0').boxed().toList();
    return new PolicySettingsResponse(
        weekdays,
        policy.getOpensAt(),
        policy.getClosesAt(),
        policy.getApplyCutoff(),
        settings.getBoolean(AppSetting.USE_HOLIDAYS));
  }
}
