package kr.ac.dongyang.loan.rental;

import jakarta.validation.Valid;
import kr.ac.dongyang.loan.rental.dto.ApplicationRequest;
import kr.ac.dongyang.loan.rental.dto.ApplicationResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 학생 대여 신청 (로그인 없이 사용, CSRF 토큰 필요) */
@RestController
public class ApplicationController {

  private final ApplicationService applicationService;

  public ApplicationController(ApplicationService applicationService) {
    this.applicationService = applicationService;
  }

  @PostMapping("/api/applications")
  @ResponseStatus(HttpStatus.CREATED)
  public ApplicationResponse apply(@Valid @RequestBody ApplicationRequest body) {
    return applicationService.apply(body);
  }
}
