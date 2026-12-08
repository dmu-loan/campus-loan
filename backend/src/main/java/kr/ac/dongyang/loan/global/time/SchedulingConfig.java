package kr.ac.dongyang.loan.global.time;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 공휴일 갱신, 문자 발송, 반납 안내·연체 안내 같은 예약 작업을 켭니다.
 *
 * <p>테스트에서는 app.scheduling.enabled=false로 꺼서, 예약 작업이 테스트 데이터와 겹치지 않게 합니다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
@EnableScheduling
public class SchedulingConfig {}
