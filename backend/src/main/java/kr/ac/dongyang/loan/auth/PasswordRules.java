package kr.ac.dongyang.loan.auth;

import java.nio.charset.StandardCharsets;

/** 관리자 비밀번호 규칙: 8자 이상, UTF-8 72바이트 이하 (BCrypt는 72바이트 뒤를 무시합니다). */
public final class PasswordRules {

  public static final int MIN_LENGTH = 8;
  public static final int MAX_BYTES = 72;

  private PasswordRules() {}

  /** 규칙에 맞으면 null, 아니면 안내 문구를 돌려줍니다. */
  public static String violation(String password) {
    if (password == null || password.length() < MIN_LENGTH) {
      return "비밀번호는 " + MIN_LENGTH + "자 이상이어야 합니다.";
    }
    if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
      return "비밀번호가 너무 깁니다. (" + MAX_BYTES + "바이트 이하)";
    }
    return null;
  }
}
