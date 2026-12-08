package kr.ac.dongyang.loan.borrower.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SuspensionRequest(
    @NotNull(message = "제한 또는 해제를 선택해 주세요.") Boolean suspended,
    @NotBlank(message = "사유를 적어 주세요.") @Size(max = 180, message = "사유는 180자 이내로 적어 주세요.")
        String reason) {}
