package kr.ac.dongyang.loan.rental;

import jakarta.validation.Valid;
import java.util.List;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.rental.dto.AdminApplicationDetailResponse;
import kr.ac.dongyang.loan.rental.dto.AdminApplicationResponse;
import kr.ac.dongyang.loan.rental.dto.ApproveRequest;
import kr.ac.dongyang.loan.rental.dto.CancelRequest;
import kr.ac.dongyang.loan.rental.dto.LoanResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/applications")
public class AdminApplicationController {

  private final AdminApplicationService applicationService;

  public AdminApplicationController(AdminApplicationService applicationService) {
    this.applicationService = applicationService;
  }

  @GetMapping
  public List<AdminApplicationResponse> list(
      @RequestParam(defaultValue = "PENDING") RequestStatus status,
      @RequestParam(required = false) String q) {
    return applicationService.list(status, q);
  }

  @GetMapping("/{id}")
  public AdminApplicationDetailResponse detail(@PathVariable Long id) {
    return applicationService.detail(id);
  }

  @PostMapping("/{id}/approve")
  public LoanResponse approve(
      @PathVariable Long id,
      @Valid @RequestBody ApproveRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return applicationService.approve(id, body, admin);
  }

  @PostMapping("/{id}/cancel")
  public ResponseEntity<Void> cancel(
      @PathVariable Long id,
      @Valid @RequestBody CancelRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    applicationService.cancel(id, body.reason(), admin);
    return ResponseEntity.noContent().build();
  }
}
