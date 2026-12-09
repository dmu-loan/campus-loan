package kr.ac.dongyang.loan.auth;

import java.util.UUID;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import kr.ac.dongyang.loan.staff.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 서버가 시작될 때 최초 MASTER 계정을 준비합니다.
 *
 * <ul>
 *   <li>계정이 없으면 ADMIN_USERNAME·ADMIN_PASSWORD로 만듭니다. (임원과 연결되지 않은 계정)
 *   <li>있는데 비밀번호가 다르면 새 비밀번호로 바꿉니다. 비밀번호를 잊었을 때 .env를 고치고 재시작하면 됩니다.
 *   <li>ADMIN_USERNAME을 바꿨으면 예전 아이디의 최고 관리자 계정을 해제합니다. 임원 관리 화면에 나오지 않는 계정이라 남겨 두면 예전 비밀번호로 계속 로그인할
 *       수 있습니다.
 *   <li>ADMIN_PASSWORD가 없거나 규칙에 맞지 않으면 서버를 시작하지 않습니다.
 * </ul>
 */
@Component
public class MasterAccountInitializer implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(MasterAccountInitializer.class);
  private static final String USERNAME_PATTERN = "[a-z0-9]{4,20}";

  private final AdminAccountRepository accounts;
  private final PasswordEncoder passwordEncoder;
  private final String username;
  private final String password;

  public MasterAccountInitializer(
      AdminAccountRepository accounts,
      PasswordEncoder passwordEncoder,
      @Value("${app.admin-username}") String username,
      @Value("${app.admin-password}") String password) {
    this.accounts = accounts;
    this.passwordEncoder = passwordEncoder;
    this.username = username;
    this.password = password;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (!username.matches(USERNAME_PATTERN)) {
      throw new IllegalStateException("ADMIN_USERNAME은 영문 소문자·숫자 4~20자여야 합니다.");
    }
    if (password == null || password.isBlank()) {
      throw new IllegalStateException(".env에 ADMIN_PASSWORD(최고 관리자 비밀번호)를 설정해 주세요.");
    }
    String violation = PasswordRules.violation(password);
    if (violation != null) {
      throw new IllegalStateException("ADMIN_PASSWORD: " + violation);
    }

    accounts.findByUsername(username).ifPresentOrElse(this::syncPassword, this::createMaster);
    revokeFormerMasters();
  }

  private void createMaster() {
    accounts.save(new AdminAccount(null, username, passwordEncoder.encode(password), Role.MASTER));
    log.info("최고 관리자 계정({})을 만들었습니다.", username);
  }

  private void syncPassword(AdminAccount account) {
    if (account.getStaff() != null) {
      throw new IllegalStateException(
          "ADMIN_USERNAME(" + username + ")이 임원 계정 아이디와 겹칩니다. 다른 아이디를 설정해 주세요.");
    }
    if (!passwordEncoder.matches(password, account.getPasswordHash())) {
      account.changePassword(passwordEncoder.encode(password));
      log.info("최고 관리자 계정({})의 비밀번호를 ADMIN_PASSWORD로 바꿨습니다.", username);
    }
  }

  private void revokeFormerMasters() {
    for (AdminAccount account : accounts.findByStaffIsNull()) {
      if (account.isRevoked() || account.getUsername().equalsIgnoreCase(username)) {
        continue;
      }
      String former = account.getUsername();
      account.revoke(passwordEncoder.encode(UUID.randomUUID().toString()));
      log.warn("ADMIN_USERNAME이 바뀌어 예전 최고 관리자 계정({})을 해제했습니다.", former);
    }
  }
}
