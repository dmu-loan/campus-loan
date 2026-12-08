package kr.ac.dongyang.loan.staff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 임원 등록. 전화번호 형식(하이픈 제거 후 숫자 10~11자리)은 서비스에서 확인합니다. */
public record StaffCreateRequest(
    @NotBlank(message = "이름을 입력해 주세요.") @Size(max = 20, message = "이름은 20자 이내로 입력해 주세요.")
        String name,
    @Size(max = 30, message = "직급은 30자 이내로 입력해 주세요.") String position,
    @NotBlank(message = "전화번호를 입력해 주세요.") String phone) {}
