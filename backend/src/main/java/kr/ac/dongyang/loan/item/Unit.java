package kr.ac.dongyang.loan.item;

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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 개별 물품(고유번호). 자동 생성 시 code는 {품목ID}-{순번} 형식입니다. */
@Entity
@Table(name = "unit")
public class Unit {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "item_id", nullable = false)
  private Item item;

  @Column(nullable = false, unique = true, length = 32)
  private String code;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.VARCHAR)
  @Column(nullable = false, length = 12)
  private UnitStatus status = UnitStatus.AVAILABLE;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  protected Unit() {}

  public Unit(Item item, String code) {
    this.item = item;
    this.code = code;
  }

  /** 승인할 때 대여 중으로 바꿉니다. */
  public void rent() {
    if (status != UnitStatus.AVAILABLE) {
      throw new IllegalStateException("대여 가능한 고유번호가 아닙니다: " + code);
    }
    status = UnitStatus.RENTED;
  }

  /** 반납하면 다시 대여 가능으로 돌립니다. */
  public void giveBack() {
    status = UnitStatus.AVAILABLE;
  }

  /** 관리자가 AVAILABLE ↔ DISABLED로 바꿉니다. 대여 중 상태는 승인·반납으로만 바뀝니다. */
  public void changeStatus(UnitStatus next) {
    if (status == UnitStatus.RENTED || next == UnitStatus.RENTED) {
      throw new IllegalStateException("대여 중 상태는 승인·반납으로만 바뀝니다: " + code);
    }
    status = next;
  }

  public Long getId() {
    return id;
  }

  public Item getItem() {
    return item;
  }

  public String getCode() {
    return code;
  }

  public UnitStatus getStatus() {
    return status;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
