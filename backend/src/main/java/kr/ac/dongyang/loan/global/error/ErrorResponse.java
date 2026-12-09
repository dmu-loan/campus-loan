package kr.ac.dongyang.loan.global.error;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 모든 에러 응답의 본문. 프론트엔드는 message를 그대로 사용자에게 보여 줍니다.
 *
 * <p>code는 화면이 상태 코드만으로 구분할 수 없을 때만 붙입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String message, String code) {

  /** 동시에 들어온 요청과 겹쳐 처리하지 못함 (409). 앞선 같은 요청이 처리됐을 수 있어 같은 요청을 다시 보내면 됩니다. */
  public static final String CONCURRENT_REQUEST = "CONCURRENT_REQUEST";

  public ErrorResponse(String message) {
    this(message, null);
  }
}
