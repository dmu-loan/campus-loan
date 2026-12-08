package kr.ac.dongyang.loan.policy.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import java.util.List;

/** 운영 정책 변경. 모든 필드 필수. 시각 순서와 요일 중복은 서비스에서 확인합니다. */
public record PolicySettingsRequest(
    @NotEmpty(message = "운영 요일을 하나 이상 선택해 주세요.")
        List<
                @NotNull(message = "운영 요일 값이 올바르지 않습니다.")
                @Min(value = 1, message = "운영 요일은 1(월)~7(일)로 보내 주세요.")
                @Max(value = 7, message = "운영 요일은 1(월)~7(일)로 보내 주세요.") Integer>
            weekdays,
    @NotNull(message = "운영 시작 시각을 입력해 주세요.") LocalTime opens,
    @NotNull(message = "운영 종료 시각을 입력해 주세요.") LocalTime closes,
    @NotNull(message = "신청 마감 시각을 입력해 주세요.") LocalTime applyCutoff,
    @NotNull(message = "공휴일 자동 휴무 여부를 선택해 주세요.") Boolean useHolidays) {}
