package kr.ac.dongyang.loan.staff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import kr.ac.dongyang.loan.staff.Role;

/** 계정 발급·변경. password는 처음 발급할 때만 필수이고, 이미 계정이 있을 때 null이면 그대로 둡니다. */
public record AccountRequest(
    @NotBlank(message = "아이디를 입력해 주세요.")
        @Pattern(regexp = "[a-z0-9]{4,20}", message = "아이디는 영문 소문자·숫자 4~20자로 입력해 주세요.")
        String username,
    String password,
    @NotNull(message = "권한을 선택해 주세요.") Role role) {}
