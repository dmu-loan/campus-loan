package kr.ac.dongyang.loan.auth;

import java.util.Optional;
import kr.ac.dongyang.loan.auth.dto.MeResponse;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

  private static final String LOGIN_FAILED = "아이디 또는 비밀번호가 올바르지 않습니다.";

  private final AdminAccountRepository accounts;
  private final PasswordEncoder passwordEncoder;
  private final LoginAttemptLimiter attempts;

  /** 없는 아이디도 비밀번호 비교 시간을 같게 만들어, 응답 시간으로 아이디 존재 여부를 알 수 없게 합니다. */
  private final String dummyHash;

  public AuthService(
      AdminAccountRepository accounts,
      PasswordEncoder passwordEncoder,
      LoginAttemptLimiter attempts) {
    this.accounts = accounts;
    this.passwordEncoder = passwordEncoder;
    this.attempts = attempts;
    this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
  }

  /** 아이디·비밀번호를 확인하고 세션에 저장할 로그인 정보를 돌려줍니다. 틀리면 401, 너무 많이 틀렸으면 429. */
  @Transactional(readOnly = true)
  public LoginResult login(String username, String password) {
    attempts.checkAllowed(username);
    Optional<AdminAccount> found = accounts.findByUsername(username);
    String hash = found.map(AdminAccount::getPasswordHash).orElse(dummyHash);
    boolean matches = passwordEncoder.matches(password, hash);
    Optional<AdminAccount> account = found.filter(a -> matches && a.canLogin());
    if (account.isEmpty()) {
      attempts.recordFailure(username);
      throw ApiException.unauthorized(LOGIN_FAILED);
    }
    attempts.recordSuccess(username);
    return new LoginResult(toPrincipal(account.get()), MeResponse.from(account.get()));
  }

  @Transactional(readOnly = true)
  public MeResponse me(AdminPrincipal principal) {
    return accounts
        .findById(principal.accountId())
        .map(MeResponse::from)
        .orElseThrow(() -> ApiException.unauthorized("로그인이 필요합니다."));
  }

  /**
   * 세션의 로그인 정보가 아직 유효한지 확인합니다.
   *
   * @return 유효하면 최신 로그인 정보(권한이 바뀌었으면 새 권한), 끊어야 하면 빈 값
   */
  @Transactional(readOnly = true)
  public Optional<AdminPrincipal> recheck(AdminPrincipal principal) {
    return accounts
        .findById(principal.accountId())
        .filter(a -> a.getSessionKey().equals(principal.sessionKey()) && a.canLogin())
        .map(AuthService::toPrincipal);
  }

  private static AdminPrincipal toPrincipal(AdminAccount account) {
    return new AdminPrincipal(
        account.getId(), account.getUsername(), account.getRole(), account.getSessionKey());
  }

  public record LoginResult(AdminPrincipal principal, MeResponse me) {}
}
