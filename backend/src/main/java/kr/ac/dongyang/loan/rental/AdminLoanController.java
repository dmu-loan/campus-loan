package kr.ac.dongyang.loan.rental;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.rental.dto.LateFixRequest;
import kr.ac.dongyang.loan.rental.dto.LoanResponse;
import kr.ac.dongyang.loan.rental.dto.SettlementRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/loans")
public class AdminLoanController {

  private final AdminLoanService loanService;

  public AdminLoanController(AdminLoanService loanService) {
    this.loanService = loanService;
  }

  @GetMapping
  public List<LoanResponse> list(
      @RequestParam(required = false) LoanStatus status,
      @RequestParam(required = false) Boolean late,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to) {
    return loanService.list(status, late, q, from, to);
  }

  @GetMapping("/{id}")
  public LoanResponse detail(@PathVariable Long id) {
    return loanService.detail(id);
  }

  @PostMapping("/{id}/return")
  public LoanResponse giveBack(
      @PathVariable Long id,
      @RequestBody SettlementRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return loanService.giveBack(id, body, admin);
  }

  @PostMapping("/{id}/settle")
  public LoanResponse settle(
      @PathVariable Long id,
      @RequestBody SettlementRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return loanService.settle(id, body, admin);
  }

  @PatchMapping("/{id}/late")
  public LoanResponse fixLate(
      @PathVariable Long id,
      @Valid @RequestBody LateFixRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return loanService.fixLate(id, body, admin);
  }
}
