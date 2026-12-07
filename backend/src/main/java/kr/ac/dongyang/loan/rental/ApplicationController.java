package kr.ac.dongyang.loan.rental;

import jakarta.validation.Valid;
import kr.ac.dongyang.loan.rental.dto.ApplicationRequest;
import kr.ac.dongyang.loan.rental.dto.ApplicationResponse;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 학생 대여 신청 (로그인 없이 사용, CSRF 토큰 필요) */
@RestController
public class ApplicationController {

  private static final int MAX_ATTEMPTS = 3;

  private final ApplicationService applicationService;

  public ApplicationController(ApplicationService applicationService) {
    this.applicationService = applicationService;
  }

  @PostMapping("/api/applications")
  @ResponseStatus(HttpStatus.CREATED)
  public ApplicationResponse apply(@Valid @RequestBody ApplicationRequest body) {
    // 처음 신청하는 학번이 동시에 들어오면 학번 행 저장이 겹쳐(중복 키·교착) 한쪽 트랜잭션이 실패합니다.
    // 새 트랜잭션으로 한 번 더 시도하면 앞 요청이 만든 학번 행 잠금을 기다린 뒤 정상 판정을 받습니다
    // (같은 신청서면 처음 결과, 다른 신청서면 승인 대기 409).
    for (int attempt = 1; ; attempt++) {
      try {
        return applicationService.apply(body);
      } catch (DataIntegrityViolationException | ConcurrencyFailureException e) {
        if (attempt >= MAX_ATTEMPTS) {
          throw e;
        }
      }
    }
  }
}
