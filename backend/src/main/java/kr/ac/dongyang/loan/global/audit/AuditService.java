package kr.ac.dongyang.loan.global.audit;

import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 작업 이력을 남깁니다.
 *
 * <p>작업과 같은 트랜잭션에서 저장하므로, 작업이 실패해 되돌려지면 이력도 남지 않습니다.
 */
@Service
public class AuditService {

  private static final int DETAIL_MAX = 600;

  private final AuditLogRepository logs;
  private final AdminAccountRepository accounts;

  public AuditService(AuditLogRepository logs, AdminAccountRepository accounts) {
    this.logs = logs;
    this.accounts = accounts;
  }

  /** 관리자가 한 작업. actor에는 처리한 임원 이름(임원과 연결되지 않은 최고 관리자는 아이디)을 남깁니다. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(AdminPrincipal admin, AuditAction action, String detail) {
    String actor =
        accounts.findById(admin.accountId()).map(AuditService::actorName).orElse(admin.username());
    save(actor, action, detail);
  }

  /** 시스템이 자동으로 한 작업 (연체 자동 제한 등) */
  @Transactional(propagation = Propagation.MANDATORY)
  public void recordSystem(AuditAction action, String detail) {
    save(AuditLog.SYSTEM, action, detail);
  }

  /** 화면에 보여 줄 처리자 이름 */
  public static String actorName(AdminAccount account) {
    return account.getStaff() != null ? account.getStaff().getName() : account.getUsername();
  }

  private void save(String actor, AuditAction action, String detail) {
    String trimmed = detail.length() > DETAIL_MAX ? detail.substring(0, DETAIL_MAX) : detail;
    logs.save(new AuditLog(actor, action.name(), trimmed));
  }
}
