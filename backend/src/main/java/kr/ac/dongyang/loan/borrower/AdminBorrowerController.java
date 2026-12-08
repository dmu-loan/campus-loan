package kr.ac.dongyang.loan.borrower;

import jakarta.validation.Valid;
import java.util.List;
import kr.ac.dongyang.loan.borrower.dto.BorrowerDetailResponse;
import kr.ac.dongyang.loan.borrower.dto.BorrowerResponse;
import kr.ac.dongyang.loan.borrower.dto.LateCountRequest;
import kr.ac.dongyang.loan.borrower.dto.SuspensionRequest;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/borrowers")
public class AdminBorrowerController {

  private final AdminBorrowerService borrowerService;

  public AdminBorrowerController(AdminBorrowerService borrowerService) {
    this.borrowerService = borrowerService;
  }

  @GetMapping
  public List<BorrowerResponse> list(
      @RequestParam(required = false) String q, @RequestParam(required = false) Boolean suspended) {
    return borrowerService.list(q, suspended);
  }

  @GetMapping("/{studentNo}")
  public BorrowerDetailResponse detail(@PathVariable String studentNo) {
    return borrowerService.detail(studentNo);
  }

  @PatchMapping("/{studentNo}/suspension")
  public BorrowerResponse changeSuspension(
      @PathVariable String studentNo,
      @Valid @RequestBody SuspensionRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return borrowerService.changeSuspension(studentNo, body.suspended(), body.reason(), admin);
  }

  @PatchMapping("/{studentNo}/late-count")
  public BorrowerResponse changeLateCount(
      @PathVariable String studentNo,
      @Valid @RequestBody LateCountRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return borrowerService.changeLateCount(studentNo, body.lateCount(), body.reason(), admin);
  }
}
