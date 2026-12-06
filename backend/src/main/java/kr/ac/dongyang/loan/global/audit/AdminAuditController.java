package kr.ac.dongyang.loan.global.audit;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminAuditController {

  private final AuditService auditService;

  public AdminAuditController(AuditService auditService) {
    this.auditService = auditService;
  }

  @GetMapping("/api/admin/audit")
  public List<AuditLogResponse> recent(@RequestParam(defaultValue = "200") int limit) {
    return auditService.recent(limit);
  }
}
