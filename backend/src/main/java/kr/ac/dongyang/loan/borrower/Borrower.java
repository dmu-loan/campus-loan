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

  /** 이 횟수만큼 연체가 쌓이면 자동으로 이용 제한합니다. */
  public static final int AUTO_SUSPEND_LATE_COUNT = 3;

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

  /**
   * 연체를 한 번 더합니다. 3회 이상인데 제한되지 않은 상태면 자동으로 이용 제한합니다.
   *
   * @return 이번에 자동으로 이용 제한됐으면 true
   */
  public boolean addLate() {
    lateCount++;
    if (lateCount >= AUTO_SUSPEND_LATE_COUNT && !suspended) {
      suspended = true;
      return true;
    }
    return false;
  }

  /** 지각 정정으로 연체를 한 번 뺍니다. 0 아래로는 내려가지 않고, 이용 제한 상태는 그대로 둡니다. */
  public void removeLate() {
    lateCount = Math.max(0, lateCount - 1);
  }

  /** 관리자가 누적 연체 횟수를 바꿉니다. 이용 제한 상태는 그대로 둡니다. */
  public void changeLateCount(int lateCount) {
    this.lateCount = lateCount;
  }

  public void suspend() {
    this.suspended = true;
  }

  /** 제한을 풀어도 누적 연체 횟수는 남고, 다음 연체부터 다시 판정합니다. */
  public void release() {
    this.suspended = false;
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
