package kr.ac.dongyang.loan.duty;

import jakarta.validation.Valid;
import kr.ac.dongyang.loan.duty.dto.DutySourceRequest;
import kr.ac.dongyang.loan.duty.dto.DutySourceResponse;
import kr.ac.dongyang.loan.duty.dto.MonthlyDutyResponse;
import kr.ac.dongyang.loan.duty.dto.TodayDutyResponse;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DutyController {

  private final DutyService dutyService;

  public DutyController(DutyService dutyService) {
    this.dutyService = dutyService;
  }

  /** 학생 화면의 당직자 전화 버튼 (누구나) */
  @GetMapping("/api/duty/today")
  public TodayDutyResponse today() {
    return dutyService.today();
  }

  @GetMapping("/api/admin/duty")
  public MonthlyDutyResponse month(@RequestParam(required = false) String month) {
    return dutyService.month(month);
  }

  @PutMapping("/api/admin/duty/source")
  public DutySourceResponse connect(
      @Valid @RequestBody DutySourceRequest body, @AuthenticationPrincipal AdminPrincipal admin) {
    dutyService.connect(body.sheet(), admin);
    return new DutySourceResponse(true);
  }
}
