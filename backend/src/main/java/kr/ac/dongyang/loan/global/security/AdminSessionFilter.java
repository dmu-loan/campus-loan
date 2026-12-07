package kr.ac.dongyang.loan.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import kr.ac.dongyang.loan.auth.AuthService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 로그인한 요청마다 계정 상태를 다시 확인합니다.
 *
 * <ul>
 *   <li>계정이 삭제됐거나 비밀번호가 바뀌었거나(세션 키 변경) 임원이 비활성화됐으면 로그인을 끊습니다.
 *   <li>권한(role)이 바뀌었으면 이번 요청부터 새 권한을 적용합니다.
 * </ul>
 */
public class AdminSessionFilter extends OncePerRequestFilter {

  private final AuthService authService;
  private final AdminSessionManager sessionManager;

  public AdminSessionFilter(AuthService authService, AdminSessionManager sessionManager) {
    this.authService = authService;
    this.sessionManager = sessionManager;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof AdminPrincipal p) {
      Optional<AdminPrincipal> current = authService.recheck(p);
      if (current.isEmpty()) {
        sessionManager.logout(request);
      } else if (!current.get().equals(p)) {
        sessionManager.refresh(current.get(), request, response);
      }
    }
    chain.doFilter(request, response);
  }
}
