package kr.ac.dongyang.loan.staff;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;

/** 총학생회 임원. 비활성화해도 행은 남겨 대여 기록을 보존합니다. */
@Entity
@Table(name = "staff")
public class Staff {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 50)
  private String name;

  @Column(length = 30)
  private String position;

  @Column(length = 20)
  private String phone;

  @Column(nullable = false)
  private boolean active = true;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected Staff() {}

  public Staff(String name, String position, String phone) {
    this.name = name;
    this.position = position;
    this.phone = phone;
  }

  public void rename(String name) {
    this.name = name;
  }

  public void changePosition(String position) {
    this.position = position;
  }

  public void changePhone(String phone) {
    this.phone = phone;
  }

  /** 비활성화. 행은 남겨 이 임원이 담당한 대여 기록을 보존합니다. */
  public void deactivate() {
    this.active = false;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getPosition() {
    return position;
  }

  public String getPhone() {
    return phone;
  }

  public boolean isActive() {
    return active;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
