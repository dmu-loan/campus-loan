package kr.ac.dongyang.loan.global.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;

/** 관리자 작업 이력. 자동 처리는 actor가 "system"입니다. */
@Entity
@Table(name = "audit_log")
public class AuditLog {

  public static final String SYSTEM = "system";

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 50)
  private String actor;

  @Column(nullable = false, length = 32)
  private String action;

  @Column(nullable = false, length = 600)
  private String detail;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected AuditLog() {}

  public AuditLog(String actor, String action, String detail) {
    this.actor = actor;
    this.action = action;
    this.detail = detail;
  }

  public Long getId() {
    return id;
  }

  public String getActor() {
    return actor;
  }

  public String getAction() {
    return action;
  }

  public String getDetail() {
    return detail;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
