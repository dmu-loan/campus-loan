package kr.ac.dongyang.loan.policy.dto;

import java.time.LocalTime;
import java.util.List;

/** 관리자 운영 정책. weekdays는 월=1 ~ 일=7 */
public record PolicySettingsResponse(
    List<Integer> weekdays,
    LocalTime opens,
    LocalTime closes,
    LocalTime applyCutoff,
    boolean useHolidays) {}
