package kr.ac.dongyang.loan.global.time;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 공휴일 갱신, 반납 안내·연체 문자 같은 예약 작업을 켭니다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SchedulingConfig {}
