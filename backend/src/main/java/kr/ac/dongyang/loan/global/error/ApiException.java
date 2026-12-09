package kr.ac.dongyang.loan.global.error;

import org.springframework.http.HttpStatus;

/**
 * 서비스에서 사용자에게 안내할 오류를 던질 때 사용합니다.
 *
 * <p>입력 형식 오류는 400, 업무 규칙 위반·상태 충돌은 409를 사용합니다.
 */
public class ApiException extends RuntimeException {

  private final HttpStatus status;

  public ApiException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  public static ApiException badRequest(String message) {
    return new ApiException(HttpStatus.BAD_REQUEST, message);
  }

  public static ApiException unauthorized(String message) {
    return new ApiException(HttpStatus.UNAUTHORIZED, message);
  }

  public static ApiException notFound(String message) {
    return new ApiException(HttpStatus.NOT_FOUND, message);
  }

  public static ApiException conflict(String message) {
    return new ApiException(HttpStatus.CONFLICT, message);
  }

  public static ApiException tooManyRequests(String message) {
    return new ApiException(HttpStatus.TOO_MANY_REQUESTS, message);
  }

  public HttpStatus getStatus() {
    return status;
  }
}
