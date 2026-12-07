package kr.ac.dongyang.loan.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/** 로그인 정보를 세션에 저장·갱신·삭제합니다. */
@Component
public class AdminSessionManager {

  private final SecurityContextRepository contextRepository;
  private final CsrfTokenRepository csrfTokenRepository;
  private final SessionAuthenticationStrategy sessionIdStrategy =
      new ChangeSessionIdAuthenticationStrategy();

  public AdminSessionManager(
      SecurityContextRepository contextRepository, CsrfTokenRepository csrfTokenRepository) {
    this.contextRepository = contextRepository;
    this.csrfTokenRepository = csrfTokenRepository;
  }

  /**
   * 로그인 정보를 세션에 저장합니다.
   *
   * <p>세션 ID를 새로 바꿔(세션 고정 공격 방지) 로그인 전 세션 ID로는 접근할 수 없게 하고, CSRF 토큰도 새 값으로 발급합니다.
   */
  public void login(
      AdminPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
    Authentication authentication = toAuthentication(principal);
    sessionIdStrategy.onAuthentication(authentication, request, response);
    CsrfToken csrfToken = csrfTokenRepository.generateToken(request);
    csrfTokenRepository.saveToken(csrfToken, request, response);
    save(authentication, request, response);
  }

  /** 권한이 바뀐 계정의 세션 정보를 새 값으로 바꿉니다. */
  public void refresh(
      AdminPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
    save(toAuthentication(principal), request, response);
  }

  public void logout(HttpServletRequest request) {
    SecurityContextHolder.clearContext();
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
  }

  private void save(
      Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    contextRepository.saveContext(context, request, response);
  }

  private static Authentication toAuthentication(AdminPrincipal principal) {
    return UsernamePasswordAuthenticationToken.authenticated(
        principal, null, principal.authorities());
  }
}
