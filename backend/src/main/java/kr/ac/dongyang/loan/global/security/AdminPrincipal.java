package kr.ac.dongyang.loan.global.security;

import java.io.Serializable;
import java.util.List;
import kr.ac.dongyang.loan.staff.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * 세션에 저장하는 로그인 정보.
 *
 * <p>sessionKey는 로그인할 때의 계정 세션 키입니다. 요청마다 DB 값과 비교해, 비밀번호가 바뀌었으면 로그인을 끊습니다.
 */
public record AdminPrincipal(Long accountId, String username, Role role, String sessionKey)
    implements Serializable {

  public List<GrantedAuthority> authorities() {
    return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
  }
}
