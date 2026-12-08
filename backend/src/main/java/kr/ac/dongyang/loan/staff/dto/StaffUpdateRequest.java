package kr.ac.dongyang.loan.staff.dto;

import tools.jackson.databind.JsonNode;

/**
 * 임원 수정. 보낸 필드만 바꿉니다 (null이면 그대로).
 *
 * <p>position만 비울 수 있어, "보내지 않음"(자바 null)과 "null로 보냄"(NullNode)을 구분하려고 JSON 값 그대로 받습니다.
 */
public record StaffUpdateRequest(String name, JsonNode position, String phone) {}
