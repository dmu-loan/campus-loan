package kr.ac.dongyang.loan.duty.dto;

import jakarta.validation.constraints.NotBlank;

public record DutySourceRequest(
    @NotBlank(message = "Google Sheets 공유 주소나 문서 ID를 입력해 주세요.") String sheet) {}
