package kr.ac.dongyang.loan.policy;

import jakarta.validation.Valid;
import java.util.List;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.policy.dto.ClosureRequest;
import kr.ac.dongyang.loan.policy.dto.ClosureResponse;
import kr.ac.dongyang.loan.policy.dto.HolidayResponse;
import kr.ac.dongyang.loan.policy.dto.PolicySettingsRequest;
import kr.ac.dongyang.loan.policy.dto.PolicySettingsResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminPolicyController {

  private final AdminPolicyService policyService;

  public AdminPolicyController(AdminPolicyService policyService) {
    this.policyService = policyService;
  }

  @GetMapping("/policy")
  public PolicySettingsResponse policy() {
    return policyService.policy();
  }

  @PutMapping("/policy")
  public PolicySettingsResponse updatePolicy(
      @Valid @RequestBody PolicySettingsRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return policyService.updatePolicy(body, admin);
  }

  @GetMapping("/closures")
  public List<ClosureResponse> closures(@RequestParam(defaultValue = "false") boolean includePast) {
    return policyService.closures(includePast);
  }

  @PostMapping("/closures")
  public ResponseEntity<ClosureResponse> addClosure(
      @Valid @RequestBody ClosureRequest body, @AuthenticationPrincipal AdminPrincipal admin) {
    return ResponseEntity.status(HttpStatus.CREATED).body(policyService.addClosure(body, admin));
  }

  @DeleteMapping("/closures/{id}")
  public ResponseEntity<Void> deleteClosure(
      @PathVariable Long id, @AuthenticationPrincipal AdminPrincipal admin) {
    policyService.deleteClosure(id, admin);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/holidays")
  public List<HolidayResponse> holidays(@RequestParam(required = false) Integer year) {
    return policyService.holidays(year);
  }
}
