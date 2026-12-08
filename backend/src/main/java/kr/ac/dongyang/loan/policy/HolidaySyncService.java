package kr.ac.dongyang.loan.policy;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import kr.ac.dongyang.loan.policy.HolidayApiParser.ParsedHoliday;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * 공공데이터포털 특일 정보 API에서 올해·내년 공휴일을 받아 holiday 테이블을 갱신합니다.
 *
 * <p>서버 시작 시 한 번, 이후 매일 04:00에 실행합니다. 서비스 키(HOLIDAY_API_KEY)가 없으면 아무것도 하지 않고, 받아 오지 못하면 기존 저장값을 그대로
 * 둡니다.
 */
@Service
public class HolidaySyncService {

  private static final Logger log = LoggerFactory.getLogger(HolidaySyncService.class);
  private static final String ENDPOINT =
      "https://apis.data.go.kr/B090041/openapi/service/SpcdeInfoService/getRestDeInfo";

  private final String serviceKey;
  private final Clock clock;
  private final HolidayRepository holidays;
  private final TransactionTemplate transaction;
  private final JsonMapper jsonMapper;
  private final RestClient http;

  public HolidaySyncService(
      @Value("${app.holidays.service-key:}") String serviceKey,
      Clock clock,
      HolidayRepository holidays,
      TransactionTemplate transaction,
      JsonMapper jsonMapper) {
    this.serviceKey = serviceKey.strip();
    this.clock = clock;
    this.holidays = holidays;
    this.transaction = transaction;
    this.jsonMapper = jsonMapper;
    HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
    factory.setReadTimeout(Duration.ofSeconds(10));
    this.http = RestClient.builder().requestFactory(factory).build();
  }

  @EventListener(ApplicationReadyEvent.class)
  public void syncOnStartup() {
    syncUpcoming();
  }

  @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
  public void syncUpcoming() {
    if (serviceKey.isEmpty()) {
      log.info("HOLIDAY_API_KEY가 없어 공휴일을 갱신하지 않습니다.");
      return;
    }
    int year = LocalDate.now(clock).getYear();
    for (int y = year; y <= year + 1; y++) {
      try {
        int count = sync(y);
        log.info("{}년 공휴일 {}건을 갱신했습니다.", y, count);
      } catch (RuntimeException e) {
        log.warn("{}년 공휴일을 받아 오지 못해 기존 값을 유지합니다: {}", y, e.getMessage());
      }
    }
  }

  /** 한 해의 공휴일을 받아 그 해 저장값을 통째로 바꿉니다. */
  int sync(int year) {
    String body = http.get().uri(uri(year)).retrieve().body(String.class);
    List<ParsedHoliday> parsed = HolidayApiParser.parse(jsonMapper.readTree(body), year);
    return replaceYear(year, parsed) ? parsed.size() : 0;
  }

  /**
   * 그 해 저장값을 받아 온 목록으로 통째로 바꿉니다.
   *
   * <p>정상 응답이라도 목록이 비어 있으면(내년 공휴일이 아직 공개되지 않은 경우 등) 바꾸지 않습니다. 한 해에 공휴일이 하나도 없는 일은 없으므로 빈 목록으로 기존 값을
   * 지우지 않습니다.
   *
   * @return 저장값을 바꿨으면 true
   */
  boolean replaceYear(int year, List<ParsedHoliday> parsed) {
    if (parsed.isEmpty()) {
      log.info("{}년 공휴일 응답이 비어 있어 기존 값을 유지합니다.", year);
      return false;
    }
    LocalDateTime fetchedAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    transaction.executeWithoutResult(
        status -> {
          // 엔티티 단위로 지우고 flush해야 같은 날짜를 다시 저장할 때 INSERT로 들어갑니다.
          holidays.deleteAll(
              holidays.findByDateBetweenOrderByDateAsc(
                  LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)));
          holidays.flush();
          holidays.saveAll(
              parsed.stream().map(p -> new Holiday(p.date(), p.name(), fetchedAt)).toList());
        });
    return true;
  }

  /** 포털에서 받은 키가 이미 URL 인코딩된 형태(%가 들어 있음)면 그대로, 아니면 인코딩해서 붙입니다. */
  private URI uri(int year) {
    String key =
        serviceKey.contains("%")
            ? serviceKey
            : URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
    return URI.create(
        ENDPOINT + "?serviceKey=" + key + "&solYear=" + year + "&numOfRows=100&_type=json");
  }
}
