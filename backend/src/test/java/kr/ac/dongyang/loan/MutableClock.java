package kr.ac.dongyang.loan;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import kr.ac.dongyang.loan.global.time.ClockConfig;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** 테스트에서 "지금"을 원하는 시각으로 바꿀 수 있는 시계 */
public class MutableClock extends Clock {

  private Instant instant = Instant.now();

  public void set(LocalDateTime seoulTime) {
    this.instant = seoulTime.atZone(ClockConfig.SEOUL).toInstant();
  }

  @Override
  public ZoneId getZone() {
    return ClockConfig.SEOUL;
  }

  @Override
  public Clock withZone(ZoneId zone) {
    return Clock.fixed(instant, zone);
  }

  @Override
  public Instant instant() {
    return instant;
  }

  /** 실제 시계 대신 MutableClock을 쓰게 합니다. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {

    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }
}
