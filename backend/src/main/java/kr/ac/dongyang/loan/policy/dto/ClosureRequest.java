package kr.ac.dongyang.loan.policy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 대여 중단 기간 추가. 하루만 쉬면 시작일과 종료일을 같게 보냅니다. */
public record ClosureRequest(
    @NotNull(message = "시작일을 입력해 주세요.") LocalDate startsOn,
    @NotNull(message = "종료일을 입력해 주세요.") LocalDate endsOn,
    @NotBlank(message = "사유를 입력해 주세요.") @Size(max = 100, message = "사유는 100자 이내로 입력해 주세요.")
        String reason) {}
