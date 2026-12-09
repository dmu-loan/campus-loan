package kr.ac.dongyang.loan.global.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** 컨트롤러에서 난 예외를 { "message": "..." } 형식으로 바꿉니다. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(ApiException.class)
  ResponseEntity<ErrorResponse> handleApi(ApiException e) {
    return respond(e.getStatus(), e.getMessage());
  }

  /** 요청 본문 검사(@Valid) 실패. 첫 번째 오류의 안내 문구를 보여 줍니다. */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<ErrorResponse> handleInvalid(MethodArgumentNotValidException e) {
    String message =
        e.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(FieldError::getDefaultMessage)
            .orElse("입력값을 확인해 주세요.");
    return respond(HttpStatus.BAD_REQUEST, message);
  }

  @ExceptionHandler({
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class,
    MissingServletRequestParameterException.class
  })
  ResponseEntity<ErrorResponse> handleUnreadable(Exception e) {
    return respond(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다.");
  }

  /** 업로드 파일이 설정(spring.servlet.multipart)보다 큼 */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  ResponseEntity<ErrorResponse> handleTooLarge(MaxUploadSizeExceededException e) {
    return respond(HttpStatus.BAD_REQUEST, "파일은 5MB 이하만 올릴 수 있습니다.");
  }

  @ExceptionHandler(MultipartException.class)
  ResponseEntity<ErrorResponse> handleMultipart(MultipartException e) {
    return respond(HttpStatus.BAD_REQUEST, "파일 업로드 형식이 올바르지 않습니다.");
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  ResponseEntity<ErrorResponse> handleMediaType(HttpMediaTypeNotSupportedException e) {
    return respond(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "JSON 형식으로 요청해 주세요.");
  }

  @ExceptionHandler(NoResourceFoundException.class)
  ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException e) {
    return respond(HttpStatus.NOT_FOUND, "요청한 주소를 찾을 수 없습니다.");
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  ResponseEntity<ErrorResponse> handleMethod(HttpRequestMethodNotSupportedException e) {
    return respond(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다.");
  }

  /** 동시에 들어온 요청이 같은 유일값(신청 토큰, 학번 등)을 만들려고 하거나 잠금이 교착됐을 때 */
  @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class})
  ResponseEntity<ErrorResponse> handleConflict(DataAccessException e) {
    log.warn("데이터 제약 위반: {}", e.getMostSpecificCause().getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(
            new ErrorResponse("다른 요청과 겹쳤습니다. 잠시 후 다시 시도해 주세요.", ErrorResponse.CONCURRENT_REQUEST));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
    log.error("처리하지 못한 오류", e);
    return respond(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");
  }

  private static ResponseEntity<ErrorResponse> respond(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(new ErrorResponse(message));
  }
}
