package kr.ac.dongyang.loan.item.dto;

import jakarta.validation.constraints.NotNull;
import kr.ac.dongyang.loan.item.UnitStatus;

/** AVAILABLE ↔ DISABLED만 바꿀 수 있습니다 (RENTED는 서비스에서 400). */
public record UnitStatusRequest(@NotNull(message = "상태를 선택해 주세요.") UnitStatus status) {}
