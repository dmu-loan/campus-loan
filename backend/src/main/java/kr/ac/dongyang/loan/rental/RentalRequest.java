package kr.ac.dongyang.loan.rental;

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
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.item.Item;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 학생의 대여 신청. 지우지 않고, 취소하면 CANCELED와 사유를 남깁니다. */
@Entity
@Table(name = "rental_request")
public class RentalRequest {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** 프론트가 만든 UUID. 같은 값으로 다시 보내면 새로 접수하지 않습니다. */
  @Column(name = "request_token", nullable = false, unique = true, length = 40)
  private String requestToken;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "student_no", nullable = false)
  private Borrower borrower;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "item_id", nullable = false)
  private Item item;

  @Column(nullable = false, length = 50)
  private String name;

  @Column(nullable = false, length = 20)
  private String phone;

  @Column(nullable = false, length = 64)
  private String faculty;

  @Column(nullable = false, length = 64)
  private String department;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(nullable = false, length = 16)
  private RequestStatus status = RequestStatus.PENDING;

  @Column(name = "cancel_reason", length = 180)
  private String cancelReason;

  @Column(name = "consent_at", nullable = false)
  private LocalDateTime consentAt;

  /** 신청 시각. 다른 시각들과 같은 서버 시계(Clock) 기준으로 남기려고 동의 시각과 같은 값을 넣습니다. */
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected RentalRequest() {}

  public RentalRequest(
      String requestToken,
      Borrower borrower,
      Item item,
      String name,
      String phone,
      String faculty,
      String department,
      LocalDateTime consentAt) {
    this.requestToken = requestToken;
    this.borrower = borrower;
    this.item = item;
    this.name = name;
    this.phone = phone;
    this.faculty = faculty;
    this.department = department;
    this.consentAt = consentAt;
    this.createdAt = consentAt;
  }

  public boolean isPending() {
    return status == RequestStatus.PENDING;
  }

  public void approve() {
    requirePending();
    status = RequestStatus.APPROVED;
  }

  public void cancel(String reason) {
    requirePending();
    status = RequestStatus.CANCELED;
    cancelReason = reason;
  }

  private void requirePending() {
    if (!isPending()) {
      throw new IllegalStateException("대기 중인 신청이 아닙니다: " + id);
    }
  }

  public Long getId() {
    return id;
  }

  public String getRequestToken() {
    return requestToken;
  }

  public Borrower getBorrower() {
    return borrower;
  }

  public Item getItem() {
    return item;
  }

  public String getName() {
    return name;
  }

  public String getPhone() {
    return phone;
  }

  public String getFaculty() {
    return faculty;
  }

  public String getDepartment() {
    return department;
  }

  public RequestStatus getStatus() {
    return status;
  }

  public String getCancelReason() {
    return cancelReason;
  }

  public LocalDateTime getConsentAt() {
    return consentAt;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
