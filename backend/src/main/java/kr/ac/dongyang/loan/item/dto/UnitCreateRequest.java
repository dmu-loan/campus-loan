package kr.ac.dongyang.loan.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnitCreateRequest(
    @NotBlank(message = "고유번호를 입력해 주세요.") @Size(max = 32, message = "고유번호는 32자 이내로 입력해 주세요.")
        String code) {}
