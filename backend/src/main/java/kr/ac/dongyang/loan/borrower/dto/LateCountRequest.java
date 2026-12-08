package kr.ac.dongyang.loan.borrower.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LateCountRequest(
    @NotNull(message = "연체 횟수를 입력해 주세요.")
        @Min(value = 0, message = "연체 횟수는 0 이상으로 입력해 주세요.")
        @Max(value = 999, message = "연체 횟수가 너무 큽니다.")
        Integer lateCount,
    @NotBlank(message = "사유를 적어 주세요.") @Size(max = 180, message = "사유는 180자 이내로 적어 주세요.")
        String reason) {}
