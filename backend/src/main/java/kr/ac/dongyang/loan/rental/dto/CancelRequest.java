package kr.ac.dongyang.loan.rental.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelRequest(
    @NotBlank(message = "취소 사유를 적어 주세요.") @Size(max = 180, message = "취소 사유는 180자 이내로 적어 주세요.")
        String reason) {}
