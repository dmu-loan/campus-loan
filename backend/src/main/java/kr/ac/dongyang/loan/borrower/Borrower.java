package kr.ac.dongyang.loan.borrower;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;

/** 신청자(학번). 처음 신청할 때 만들어지고, 연체 3회가 쌓이면 이용 제한됩니다. */
@Entity
@Table(name = "borrower")
public class Borrower {

  @Id
  @Column(name = "student_no", length = 8)
  private String studentNo;

  @Column(name = "late_count", nullable = false)
  private int lateCount;

  @Column(nullable = false)
  private boolean suspended;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected Borrower() {}

  public Borrower(String studentNo) {
    this.studentNo = studentNo;
  }

  public String getStudentNo() {
    return studentNo;
  }

  public int getLateCount() {
    return lateCount;
  }

  public boolean isSuspended() {
    return suspended;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
