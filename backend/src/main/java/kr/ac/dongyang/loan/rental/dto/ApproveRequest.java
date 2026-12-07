package kr.ac.dongyang.loan.rental.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 신청 승인. 보증금·학생증 중 하나라도 받지 않았으면 exceptionReason이 필요합니다(서비스에서 확인). */
public record ApproveRequest(
    @NotEmpty(message = "배정할 고유번호를 선택해 주세요.") List<@NotNull Long> unitIds,
    @NotNull(message = "담당 임원을 선택해 주세요.") Long staffId,
    @NotNull(message = "보증금 수령 여부를 선택해 주세요.") Boolean depositReceived,
    @NotNull(message = "학생증 수령 여부를 선택해 주세요.") Boolean cardReceived,
    @Size(max = 180, message = "예외 사유는 180자 이내로 적어 주세요.") String exceptionReason,
    @Size(max = 500, message = "비고는 500자 이내로 적어 주세요.") String memo) {}
