package kr.ac.dongyang.loan.staff;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 관리자 로그인 계정. 최초 마스터 계정은 임원과 연결되지 않습니다(staff = null). */
@Entity
@Table(name = "admin_account")
public class AdminAccount {

  /** 해제한 계정의 아이디 앞에 붙입니다. 로그인 아이디 형식([a-z0-9])에 없는 문자라 겹치지 않습니다. */
  private static final String RETIRED_PREFIX = "~retired-";

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "staff_id", unique = true)
  private Staff staff;

  @Column(nullable = false, unique = true, length = 50)
  private String username;

  @Column(name = "password_hash", nullable = false, length = 100)
  private String passwordHash;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(nullable = false, length = 10)
  private Role role;

  /** 비밀번호를 바꾸면 새 값으로 교체해 기존 로그인 세션을 끊습니다. */
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "session_key", nullable = false, length = 36)
  private String sessionKey;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected AdminAccount() {}

  public AdminAccount(Staff staff, String username, String passwordHash, Role role) {
    this.staff = staff;
    this.username = username;
    this.passwordHash = passwordHash;
    this.role = role;
    this.sessionKey = UUID.randomUUID().toString();
  }

  /** 비밀번호를 바꾸고 세션 키를 새로 만들어, 이 계정의 기존 로그인을 모두 끊습니다. */
  public void changePassword(String passwordHash) {
    this.passwordHash = passwordHash;
    this.sessionKey = UUID.randomUUID().toString();
  }

  public void changeUsername(String username) {
    this.username = username;
  }

  public void changeRole(Role role) {
    this.role = role;
  }

  /**
   * 임원 비활성화로 계정을 해제합니다. 행은 이력(restriction_history.actor_id)이 참조할 수 있어 지우지 않고, 아이디를 로그인 형식에 맞지 않는
   * 값으로 바꿔 다른 임원이 그 아이디를 다시 쓸 수 있게 합니다. 비밀번호도 쓸 수 없는 값으로 바꿔 기존 로그인을 끊습니다.
   */
  public void revoke(String unusablePasswordHash) {
    this.username = RETIRED_PREFIX + id;
    changePassword(unusablePasswordHash);
  }

  public boolean isRevoked() {
    return username.startsWith(RETIRED_PREFIX);
  }

  /** 로그인할 수 있는 계정인지. 비활성화된 임원의 계정은 로그인할 수 없습니다. */
  public boolean canLogin() {
    return !isRevoked() && (staff == null || staff.isActive());
  }

  public Long getId() {
    return id;
  }

  public Staff getStaff() {
    return staff;
  }

  public String getUsername() {
    return username;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public Role getRole() {
    return role;
  }

  public String getSessionKey() {
    return sessionKey;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
