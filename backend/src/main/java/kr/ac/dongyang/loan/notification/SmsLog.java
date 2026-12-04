package kr.ac.dongyang.loan.notification;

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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import kr.ac.dongyang.loan.rental.Loan;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 문자 발송 기록. 같은 대여에 같은 종류의 문자는 한 번만 보냅니다 (loan_id, type 유일). */
@Entity
@Table(
    name = "sms_log",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_sms_log_loan_type",
            columnNames = {"loan_id", "type"}))
public class SmsLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "loan_id", nullable = false)
  private Loan loan;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(nullable = false, length = 20)
  private SmsType type;

  @Column(nullable = false, length = 20)
  private String phone;

  @Column(nullable = false, length = 500)
  private String content;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(nullable = false, length = 10)
  private SmsStatus status = SmsStatus.PENDING;

  @Column(name = "provider_message_id", length = 64)
  private String providerMessageId;

  @Column(name = "error_message")
  private String errorMessage;

  @Column(name = "sent_at")
  private LocalDateTime sentAt;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected SmsLog() {}

  public SmsLog(Loan loan, SmsType type, String phone, String content) {
    this.loan = loan;
    this.type = type;
    this.phone = phone;
    this.content = content;
  }

  public Long getId() {
    return id;
  }

  public Loan getLoan() {
    return loan;
  }

  public SmsType getType() {
    return type;
  }

  public String getPhone() {
    return phone;
  }

  public String getContent() {
    return content;
  }

  public SmsStatus getStatus() {
    return status;
  }

  public String getProviderMessageId() {
    return providerMessageId;
  }

  public String getErrorMessage() {
    return errorMessage;
  }

  public LocalDateTime getSentAt() {
    return sentAt;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
