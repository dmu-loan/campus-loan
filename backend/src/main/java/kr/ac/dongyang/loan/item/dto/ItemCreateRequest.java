package kr.ac.dongyang.loan.item.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 물품 등록. displayOrder가 없으면 맨 뒤, quantity가 없으면 고유번호 없이 만듭니다. */
public record ItemCreateRequest(
    @NotBlank(message = "품목명을 입력해 주세요.") @Size(max = 80, message = "품목명은 80자 이내로 입력해 주세요.")
        String title,
    @NotNull(message = "반납 방식을 선택해 주세요.") Boolean nextDay,
    @Size(max = 200, message = "수령 안내는 200자 이내로 입력해 주세요.") String pickupNote,
    Integer displayOrder,
    @Min(value = 0, message = "수량은 0~100개로 입력해 주세요.")
        @Max(value = 100, message = "수량은 0~100개로 입력해 주세요.")
        Integer quantity) {}
