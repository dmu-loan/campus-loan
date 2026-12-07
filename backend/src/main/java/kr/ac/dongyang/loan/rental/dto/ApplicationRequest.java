package kr.ac.dongyang.loan.rental.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * POST /api/applications 요청.
 *
 * <p>학부·학과 조합과 전화번호(하이픈 제거 후 형식)는 서비스에서 확인합니다.
 */
public record ApplicationRequest(
    @NotBlank(message = TOKEN_MESSAGE)
        @Pattern(
            regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}",
            message = TOKEN_MESSAGE)
        String requestToken,
    @NotBlank(message = "학부를 선택해 주세요.") String faculty,
    @NotBlank(message = "학과를 선택해 주세요.") String department,
    @NotBlank(message = "학번을 입력해 주세요.")
        @Pattern(regexp = "\\d{8}", message = "학번은 숫자 8자리로 입력해 주세요.")
        String studentNo,
    @NotBlank(message = "이름을 입력해 주세요.") @Size(max = 50, message = "이름은 50자 이내로 입력해 주세요.")
        String name,
    @NotBlank(message = "전화번호를 입력해 주세요.") String phone,
    @NotNull(message = "신청할 물품을 선택해 주세요.") Long itemId,
    @AssertTrue(message = "개인정보 수집·이용에 동의해 주세요.") boolean consent) {

  static final String TOKEN_MESSAGE = "신청서를 새로고침한 뒤 다시 시도해 주세요.";
}
