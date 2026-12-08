package kr.ac.dongyang.loan.staff;

import jakarta.validation.Valid;
import java.util.List;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.staff.dto.AccountRequest;
import kr.ac.dongyang.loan.staff.dto.StaffCreateRequest;
import kr.ac.dongyang.loan.staff.dto.StaffResponse;
import kr.ac.dongyang.loan.staff.dto.StaffUpdateRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 조회(GET)는 관리자 모두, 나머지는 마스터만 (SecurityConfig의 STAFF_PATHS) */
@RestController
@RequestMapping("/api/admin/staff")
public class AdminStaffController {

  private final AdminStaffService staffService;

  public AdminStaffController(AdminStaffService staffService) {
    this.staffService = staffService;
  }

  @GetMapping
  public List<StaffResponse> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
    return staffService.list(includeInactive);
  }

  @PostMapping
  public ResponseEntity<StaffResponse> create(
      @Valid @RequestBody StaffCreateRequest body, @AuthenticationPrincipal AdminPrincipal admin) {
    return ResponseEntity.status(HttpStatus.CREATED).body(staffService.create(body, admin));
  }

  @PatchMapping("/{id}")
  public StaffResponse update(
      @PathVariable Long id,
      @RequestBody StaffUpdateRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return staffService.update(id, body, admin);
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deactivate(
      @PathVariable Long id, @AuthenticationPrincipal AdminPrincipal admin) {
    staffService.deactivate(id, admin);
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/{id}/account")
  public StaffResponse changeAccount(
      @PathVariable Long id,
      @Valid @RequestBody AccountRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return staffService.changeAccount(id, body, admin);
  }
}
