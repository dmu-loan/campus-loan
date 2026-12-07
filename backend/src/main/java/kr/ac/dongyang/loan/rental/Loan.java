package kr.ac.dongyang.loan.rental;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.staff.Staff;

/**
 * 승인된 대여 기록. 신청 하나에 대여는 하나이며, 반납 기한(dueAt)은 승인할 때 계산해 고정합니다.
 *
 * <p>배정한 고유번호는 loan_unit 테이블로 연결합니다.
 */
@Entity
@Table(name = "loan")
public class Loan {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "request_id", nullable = false, unique = true)
  private RentalRequest request;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "staff_id", nullable = false)
  private Staff staff;

  @ManyToMany
  @JoinTable(
      name = "loan_unit",
      joinColumns = @JoinColumn(name = "loan_id"),
      inverseJoinColumns = @JoinColumn(name = "unit_id"))
  private Set<Unit> units = new LinkedHashSet<>();

  @Column(name = "issued_at", nullable = false)
  private LocalDateTime issuedAt;

  @Column(name = "due_at", nullable = false)
  private LocalDateTime dueAt;

  @Column(name = "returned_at")
  private LocalDateTime returnedAt;

  @Column(nullable = false)
  private boolean late;

  @Column(name = "deposit_received", nullable = false)
  private boolean depositReceived;

  @Column(name = "student_card_received", nullable = false)
  private boolean studentCardReceived;

  @Column(name = "deposit_returned", nullable = false)
  private boolean depositReturned;

  @Column(name = "student_card_returned", nullable = false)
  private boolean studentCardReturned;

  @Column(name = "exception_reason", length = 180)
  private String exceptionReason;

  @Column(nullable = false, length = 500)
  private String memo = "";

  protected Loan() {}

  public Loan(
      RentalRequest request,
      Staff staff,
      Set<Unit> units,
      LocalDateTime issuedAt,
      LocalDateTime dueAt,
      boolean depositReceived,
      boolean studentCardReceived,
      String exceptionReason,
      String memo) {
    this.request = request;
    this.staff = staff;
    this.units.addAll(units);
    this.issuedAt = issuedAt;
    this.dueAt = dueAt;
    this.depositReceived = depositReceived;
    this.studentCardReceived = studentCardReceived;
    this.exceptionReason = exceptionReason;
    this.memo = memo == null ? "" : memo;
  }

  /**
   * 반납을 기록합니다. 기한이 지났으면 지각입니다. 받지 않은 항목은 돌려줄 것도 없으므로 무시합니다.
   *
   * @return 지각이면 true
   */
  public boolean markReturned(
      LocalDateTime returnedAt, boolean depositReturned, boolean cardReturned) {
    if (isReturned()) {
      throw new IllegalStateException("이미 반납된 대여입니다: " + id);
    }
    this.returnedAt = returnedAt;
    this.late = returnedAt.isAfter(dueAt);
    settle(depositReturned, cardReturned);
    return late;
  }

  /** 이번에 돌려준 항목만 반영합니다. 이미 돌려준 항목은 되돌리지 않습니다. */
  public void settle(boolean depositReturned, boolean cardReturned) {
    this.depositReturned |= depositReceived && depositReturned;
    this.studentCardReturned |= studentCardReceived && cardReturned;
  }

  public void changeLate(boolean late) {
    this.late = late;
  }

  public boolean isReturned() {
    return returnedAt != null;
  }

  /** 받은 보증금·학생증을 모두 돌려줬는지 */
  public boolean isSettled() {
    return (!depositReceived || depositReturned) && (!studentCardReceived || studentCardReturned);
  }

  /** 반납 기한이 지났는데 아직 반납하지 않았는지 */
  public boolean isOverdue(LocalDateTime now) {
    return !isReturned() && now.isAfter(dueAt);
  }

  public LoanStatus status(LocalDateTime now) {
    if (!isReturned()) {
      return isOverdue(now) ? LoanStatus.OVERDUE : LoanStatus.RENTED;
    }
    return isSettled() ? LoanStatus.COMPLETED : LoanStatus.AWAITING_SETTLEMENT;
  }

  public Long getId() {
    return id;
  }

  public RentalRequest getRequest() {
    return request;
  }

  public Staff getStaff() {
    return staff;
  }

  public Set<Unit> getUnits() {
    return Collections.unmodifiableSet(units);
  }

  public LocalDateTime getIssuedAt() {
    return issuedAt;
  }

  public LocalDateTime getDueAt() {
    return dueAt;
  }

  public LocalDateTime getReturnedAt() {
    return returnedAt;
  }

  public boolean isLate() {
    return late;
  }

  public boolean isDepositReceived() {
    return depositReceived;
  }

  public boolean isStudentCardReceived() {
    return studentCardReceived;
  }

  public boolean isDepositReturned() {
    return depositReturned;
  }

  public boolean isStudentCardReturned() {
    return studentCardReturned;
  }

  public String getExceptionReason() {
    return exceptionReason;
  }

  public String getMemo() {
    return memo;
  }
}
