package kr.ac.dongyang.loan.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import kr.ac.dongyang.loan.auth.dto.LoginRequest;
import kr.ac.dongyang.loan.auth.dto.MeResponse;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.global.security.AdminSessionManager;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인·내 정보. 로그아웃(POST /api/auth/logout)은 Spring Security가 처리합니다. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;
  private final AdminSessionManager sessionManager;

  public AuthController(AuthService authService, AdminSessionManager sessionManager) {
    this.authService = authService;
    this.sessionManager = sessionManager;
  }

  @PostMapping("/login")
  public MeResponse login(
      @Valid @RequestBody LoginRequest body,
      HttpServletRequest request,
      HttpServletResponse response) {
    AuthService.LoginResult result = authService.login(body.username(), body.password());
    sessionManager.login(result.principal(), request, response);
    return result.me();
  }

  @GetMapping("/me")
  public MeResponse me(@AuthenticationPrincipal AdminPrincipal principal) {
    return authService.me(principal);
  }
}
