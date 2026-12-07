package kr.ac.dongyang.loan.global.time;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 업무 시각을 읽는 시계. 서비스는 LocalDateTime.now() 대신 LocalDateTime.now(clock)을 씁니다.
 *
 * <p>테스트에서 원하는 시각으로 바꿔 운영시간·신청 마감을 확인할 수 있습니다.
 */
@Configuration
public class ClockConfig {

  public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

  @Bean
  Clock clock() {
    return Clock.system(SEOUL);
  }
}
