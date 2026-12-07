package kr.ac.dongyang.loan.rental.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LateFixRequest(
    @NotNull(message = "지각 여부를 선택해 주세요.") Boolean late,
    @NotBlank(message = "정정 사유를 적어 주세요.") @Size(max = 180, message = "정정 사유는 180자 이내로 적어 주세요.")
        String reason) {}
