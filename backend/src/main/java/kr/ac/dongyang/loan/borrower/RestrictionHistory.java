package kr.ac.dongyang.loan.borrower;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.dongyang.loan.staff.AdminAccount;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 이용 제한 설정·해제, 지각 정정, 연체 횟수 변경 이력. actor가 null이면 자동 처리입니다. */
@Entity
@Table(name = "restriction_history")
public class RestrictionHistory {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "student_no", nullable = false)
  private Borrower borrower;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(nullable = false, length = 16)
  private RestrictionAction action;

  @Column(nullable = false, length = 180)
  private String reason;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "actor_id")
  private AdminAccount actor;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected RestrictionHistory() {}

  public RestrictionHistory(
      Borrower borrower, RestrictionAction action, String reason, AdminAccount actor) {
    this.borrower = borrower;
    this.action = action;
    this.reason = reason;
    this.actor = actor;
  }

  public Long getId() {
    return id;
  }

  public Borrower getBorrower() {
    return borrower;
  }

  public RestrictionAction getAction() {
    return action;
  }

  public String getReason() {
    return reason;
  }

  public AdminAccount getActor() {
    return actor;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
