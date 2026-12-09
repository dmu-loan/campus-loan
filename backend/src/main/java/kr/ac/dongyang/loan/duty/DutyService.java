package kr.ac.dongyang.loan.duty;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.dongyang.loan.duty.DutySheetFetcher.SheetUnavailableException;
import kr.ac.dongyang.loan.duty.DutySheetParser.InvalidDutySheetException;
import kr.ac.dongyang.loan.duty.DutySheetParser.Slot;
import kr.ac.dongyang.loan.duty.dto.MonthlyDutyResponse;
import kr.ac.dongyang.loan.duty.dto.TodayDutyResponse;
import kr.ac.dongyang.loan.duty.dto.TodayDutyResponse.Contact;
import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.global.setting.AppSetting;
import kr.ac.dongyang.loan.global.setting.AppSettingService;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Google Sheets 당직표를 읽어 오늘 당직 연락처와 월별 당직표를 만듭니다.
 *
 * <p>시트는 app_setting.duty_sheet_id, 없으면 .env의 SHEETS_ID를 씁니다. 같은 시트·같은 달은 1분 동안 캐시하고, 읽지 못했으면 그 결과도
 * 30초 동안 기억해 요청마다 Google 응답(최대 7초)을 기다리지 않게 합니다.
 */
@Service
public class DutyService {

  private static final Logger log = LoggerFactory.getLogger(DutyService.class);
  private static final Duration CACHE_TTL = Duration.ofMinutes(1);
  private static final Duration FAILURE_TTL = Duration.ofSeconds(30);
  private static final Pattern SHEET_INPUT =
      Pattern.compile(
          "(?:https://docs\\.google\\.com/spreadsheets/d/)?([A-Za-z0-9_-]{20,128})(?:[/?#][^\\s]*)?");

  /** 시트에 사람 이름 대신 적힌 휴무 표시 (임원 이름과 같지 않을 때만 걸러 냄) */
  private static final Pattern NOT_A_PERSON =
      Pattern.compile(".*(휴일|휴무|공휴|시험|고사|방학|준비|대체|휴강|미운영|없음).*|-+");

  private static final String UNREADABLE = "연결된 당직표를 읽을 수 없습니다. 시트 공개 설정과 형식을 확인해 주세요.";
  private static final String NOT_A_DUTY_SHEET =
      "당직표 형식이 아닙니다. 탭 제목(예: 2026년 11월)과 일~토 달력 칸에 날짜가 있는지 확인해 주세요.";

  private final Clock clock;
  private final DutySheetFetcher fetcher;
  private final AppSettingService settings;
  private final StaffRepository staffs;
  private final AuditService audit;
  private final TransactionTemplate transaction;
  private final String defaultSheetId;
  private final Map<String, Cached> cache = new ConcurrentHashMap<>();

  public DutyService(
      Clock clock,
      DutySheetFetcher fetcher,
      AppSettingService settings,
      StaffRepository staffs,
      AuditService audit,
      TransactionTemplate transaction,
      @Value("${app.sheets.id:}") String defaultSheetId) {
    this.clock = clock;
    this.fetcher = fetcher;
    this.settings = settings;
    this.staffs = staffs;
    this.audit = audit;
    this.transaction = transaction;
    this.defaultSheetId = defaultSheetId.strip();
  }

  /** 학생용. 시트를 못 읽거나 연락처가 없으면 빈 목록 (오류를 내지 않음) */
  public TodayDutyResponse today() {
    LocalDate today = LocalDate.now(clock);
    List<Contact> contacts = new ArrayList<>();
    Optional<String> sheetId = sheetId();
    if (sheetId.isPresent()) {
      try {
        List<Slot> slots =
            load(sheetId.get(), YearMonth.from(today))
                .map(days -> days.getOrDefault(today, List.of()))
                .orElse(List.of());
        Map<String, Staff> byName = activeStaffByName();
        Set<Long> added = new LinkedHashSet<>();
        for (Slot slot : slots) {
          Staff staff = byName.get(slot.name());
          if (staff != null && staff.getPhone() != null && added.add(staff.getId())) {
            contacts.add(new Contact("당직자 " + (char) ('A' + contacts.size()), staff.getPhone()));
          }
        }
      } catch (SheetUnavailableException | InvalidDutySheetException e) {
        log.warn("오늘 당직표를 읽지 못했습니다: {}", e.getMessage());
      }
    }
    return new TodayDutyResponse(today, contacts);
  }

  /** 관리자 월별 당직표. month가 없으면 이번 달 */
  public MonthlyDutyResponse month(String month) {
    YearMonth ym = parseMonth(month);
    Optional<String> sheetId = sheetId();
    if (sheetId.isEmpty()) {
      return new MonthlyDutyResponse(ym.toString(), false, false, List.of());
    }
    Optional<Map<LocalDate, List<Slot>>> loaded;
    try {
      loaded = load(sheetId.get(), ym);
    } catch (SheetUnavailableException e) {
      throw ApiException.conflict(UNREADABLE);
    } catch (InvalidDutySheetException e) {
      throw ApiException.conflict(NOT_A_DUTY_SHEET);
    }
    if (loaded.isEmpty()) {
      // 시트는 연결돼 있지만 그 달 탭이 없음
      return new MonthlyDutyResponse(ym.toString(), true, false, List.of());
    }
    Map<LocalDate, List<Slot>> days = loaded.get();
    Map<String, Staff> byName = activeStaffByName();
    List<MonthlyDutyResponse.Day> result = new ArrayList<>();
    days.forEach(
        (date, slots) -> {
          List<MonthlyDutyResponse.Slot> mapped = new ArrayList<>();
          for (Slot slot : slots) {
            Staff staff = byName.get(slot.name());
            if (staff == null && NOT_A_PERSON.matcher(slot.name()).matches()) {
              continue;
            }
            mapped.add(
                new MonthlyDutyResponse.Slot(
                    slot.label(), staff == null ? null : staff.getId(), slot.name()));
          }
          if (!mapped.isEmpty()) {
            result.add(new MonthlyDutyResponse.Day(date, mapped));
          }
        });
    return new MonthlyDutyResponse(ym.toString(), true, true, result);
  }

  /**
   * 시트 연결. 저장하기 전에 이번 달 탭을 한 번 읽어 공개돼 있는지, 당직표 형식인지 확인합니다.
   *
   * <p>이번 달 탭이 없으면 Google이 첫 번째 탭을 주므로, 받은 탭의 제목 달 기준으로 형식을 확인합니다.
   */
  public void connect(String input, AdminPrincipal admin) {
    Matcher matcher = SHEET_INPUT.matcher(input.strip());
    if (!matcher.matches()) {
      throw ApiException.badRequest("Google Sheets 공유 주소나 문서 ID 형식이 아닙니다.");
    }
    String sheetId = matcher.group(1);
    String csv;
    try {
      csv = fetcher.fetchCsv(sheetId, tabName(YearMonth.now(clock)));
    } catch (SheetUnavailableException e) {
      throw ApiException.conflict("시트를 읽을 수 없습니다. \"링크가 있는 모든 사용자 보기\"로 공개했는지 확인해 주세요.");
    }
    if (!DutySheetParser.isDutySheet(CsvReader.read(csv))) {
      throw ApiException.conflict(NOT_A_DUTY_SHEET);
    }
    transaction.executeWithoutResult(
        status -> {
          settings.put(AppSetting.DUTY_SHEET_ID, sheetId);
          audit.record(admin, AuditAction.DUTY_SOURCE, "당직표 시트 연결 변경");
        });
    cache.clear();
  }

  private Optional<String> sheetId() {
    return settings
        .get(AppSetting.DUTY_SHEET_ID)
        .filter(id -> !id.isBlank())
        .or(() -> defaultSheetId.isEmpty() ? Optional.empty() : Optional.of(defaultSheetId));
  }

  /** 시트의 한 달. 탭이 없으면(제목이 다른 달) 빈 값 */
  private Optional<Map<LocalDate, List<Slot>>> load(String sheetId, YearMonth month) {
    String key = sheetId + "|" + month;
    Cached cached = cache.get(key);
    Instant now = Instant.now();
    if (cached != null && now.isBefore(cached.expiresAt())) {
      if (cached.failure() != null) {
        throw cached.failure();
      }
      return cached.days();
    }
    try {
      String csv = fetcher.fetchCsv(sheetId, tabName(month));
      Optional<Map<LocalDate, List<Slot>>> days = DutySheetParser.parse(CsvReader.read(csv), month);
      cache.put(key, new Cached(now.plus(CACHE_TTL), days, null));
      return days;
    } catch (SheetUnavailableException | InvalidDutySheetException e) {
      cache.put(key, new Cached(now.plus(FAILURE_TTL), Optional.empty(), e));
      throw e;
    }
  }

  private Map<String, Staff> activeStaffByName() {
    Map<String, Staff> byName = new HashMap<>();
    for (Staff staff : staffs.findByActiveTrueOrderByIdAsc()) {
      byName.putIfAbsent(DutySheetParser.compact(staff.getName()), staff);
    }
    return byName;
  }

  private YearMonth parseMonth(String month) {
    if (month == null || month.isBlank()) {
      return YearMonth.now(clock);
    }
    try {
      return YearMonth.parse(month.strip());
    } catch (DateTimeParseException e) {
      throw ApiException.badRequest("month는 2026-11처럼 보내 주세요.");
    }
  }

  private static String tabName(YearMonth month) {
    return month.getMonthValue() + "월";
  }

  /** 읽기에 성공했으면 days, 실패했으면 failure(같은 예외를 다시 던짐) */
  private record Cached(
      Instant expiresAt, Optional<Map<LocalDate, List<Slot>>> days, RuntimeException failure) {}
}
