package kr.ac.dongyang.loan.home;

import kr.ac.dongyang.loan.home.dto.HomeResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 학생 홈 데이터. 이 응답에서 CSRF 쿠키도 함께 발급됩니다. */
@RestController
public class HomeController {

  private final HomeService homeService;

  public HomeController(HomeService homeService) {
    this.homeService = homeService;
  }

  @GetMapping("/api/home")
  public HomeResponse home() {
    return homeService.home();
  }
}
