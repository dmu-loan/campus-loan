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

  /** 로그인할 수 있는 계정인지. 비활성화된 임원의 계정은 로그인할 수 없습니다. */
  public boolean canLogin() {
    return staff == null || staff.isActive();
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
