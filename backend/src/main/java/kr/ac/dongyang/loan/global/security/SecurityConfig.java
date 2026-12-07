package kr.ac.dongyang.loan.global.security;

import kr.ac.dongyang.loan.auth.AuthService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;

/**
 * 세션 로그인, 권한, CSRF 설정.
 *
 * <ul>
 *   <li>/api/admin/** 는 관리자(ADMIN·MASTER). 임원·계정 변경만 MASTER 전용입니다.
 *   <li>CSRF는 SPA 방식: XSRF-TOKEN 쿠키 값을 X-XSRF-TOKEN 헤더로 보내야 변경 요청이 통과합니다.
 * </ul>
 */
@Configuration
public class SecurityConfig {

  private static final String[] STAFF_PATHS = {"/api/admin/staff", "/api/admin/staff/**"};

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      CsrfTokenRepository csrfTokenRepository,
      SecurityContextRepository securityContextRepository,
      SecurityErrorHandler errorHandler,
      AuthService authService,
      AdminSessionManager sessionManager) {
    http.authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.POST, "/api/auth/login")
                    .permitAll()
                    .requestMatchers("/api/auth/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET, STAFF_PATHS)
                    .hasRole("ADMIN")
                    .requestMatchers(STAFF_PATHS)
                    .hasRole("MASTER")
                    .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .permitAll())
        .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
        .securityContext(context -> context.securityContextRepository(securityContextRepository))
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(errorHandler).accessDeniedHandler(errorHandler))
        .logout(
            logout ->
                logout
                    .logoutUrl("/api/auth/logout")
                    .logoutSuccessHandler(
                        new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                    .deleteCookies("JSESSIONID"))
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .addFilterAfter(
            new AdminSessionFilter(authService, sessionManager), SecurityContextHolderFilter.class)
        .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class);
    return http.build();
  }

  /** MASTER는 ADMIN 권한을 모두 가집니다. */
  @Bean
  static RoleHierarchy roleHierarchy() {
    return RoleHierarchyImpl.withDefaultRolePrefix().role("MASTER").implies("ADMIN").build();
  }

  @Bean
  CsrfTokenRepository csrfTokenRepository() {
    return CookieCsrfTokenRepository.withHttpOnlyFalse();
  }

  @Bean
  SecurityContextRepository securityContextRepository() {
    return new HttpSessionSecurityContextRepository();
  }

  /** BCrypt로 저장합니다. 해시 앞에 {bcrypt}가 붙어 나중에 방식을 바꿔도 기존 비밀번호를 읽을 수 있습니다. */
  @Bean
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }
}
