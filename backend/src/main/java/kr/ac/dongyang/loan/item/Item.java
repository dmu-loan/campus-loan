package kr.ac.dongyang.loan.item;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 대여 품목. 삭제하면 retiredAt만 채워 목록에서 숨기고 이력은 보존합니다. */
@Entity
@Table(name = "item")
public class Item {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 80)
  private String name;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(name = "return_policy", nullable = false, length = 16)
  private ReturnPolicy returnPolicy;

  @Column(name = "pickup_note", length = 200)
  private String pickupNote;

  @Column(name = "display_order", nullable = false)
  private int displayOrder;

  @Column(name = "retired_at")
  private LocalDateTime retiredAt;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected Item() {}

  public Item(String name, ReturnPolicy returnPolicy, String pickupNote, int displayOrder) {
    this.name = name;
    this.returnPolicy = returnPolicy;
    this.pickupNote = pickupNote;
    this.displayOrder = displayOrder;
  }

  public void rename(String name) {
    this.name = name;
  }

  /** 반납 방식을 바꿔도 이미 승인된 대여의 반납 기한은 그대로입니다. */
  public void changeReturnPolicy(ReturnPolicy returnPolicy) {
    this.returnPolicy = returnPolicy;
  }

  public void changePickupNote(String pickupNote) {
    this.pickupNote = pickupNote;
  }

  public void changeDisplayOrder(int displayOrder) {
    this.displayOrder = displayOrder;
  }

  /** 목록에서 숨깁니다. 행은 남겨 대여 이력과 통계를 보존합니다. */
  public void retire(LocalDateTime at) {
    this.retiredAt = at;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public ReturnPolicy getReturnPolicy() {
    return returnPolicy;
  }

  public String getPickupNote() {
    return pickupNote;
  }

  public int getDisplayOrder() {
    return displayOrder;
  }

  public LocalDateTime getRetiredAt() {
    return retiredAt;
  }

  public boolean isRetired() {
    return retiredAt != null;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
