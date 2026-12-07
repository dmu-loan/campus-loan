package kr.ac.dongyang.loan.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 모든 응답에 XSRF-TOKEN 쿠키를 발급합니다.
 *
 * <p>Spring Security는 토큰을 실제로 읽을 때만 쿠키를 만듭니다. 프론트엔드가 첫 요청(GET /api/home, GET /api/auth/me)만으로 쿠키를
 * 받을 수 있도록 여기서 토큰을 한 번 읽습니다.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
    if (token != null) {
      token.getToken();
    }
    chain.doFilter(request, response);
  }
}
