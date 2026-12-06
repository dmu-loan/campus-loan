package kr.ac.dongyang.loan.item.dto;

import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

/**
 * 물품 수정. 보낸 필드만 바꿉니다 (null이면 그대로).
 *
 * <p>비울 수 있는 필드는 pickupNote뿐이라, "보내지 않음"과 "null로 보냄"을 구분하려고 JSON 값 그대로 받습니다. 보내지 않으면 자바 null(그대로),
 * {@code "pickupNote": null}이면 NullNode(비우기), 문자열이면 그 값으로 바꿉니다.
 */
public record ItemUpdateRequest(
    @Size(min = 1, max = 80, message = "품목명은 1~80자로 입력해 주세요.") String title,
    Boolean nextDay,
    JsonNode pickupNote,
    Integer displayOrder) {}
