package kr.ac.dongyang.loan.policy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 공공데이터포털 특일 정보 API에서 받아 저장한 공휴일. */
@Entity
@Table(name = "holiday")
public class Holiday {

  @Id
  @Column(name = "holiday_date")
  private LocalDate date;

  @Column(nullable = false, length = 50)
  private String name;

  @Column(name = "fetched_at", nullable = false)
  private LocalDateTime fetchedAt;

  protected Holiday() {}

  public Holiday(LocalDate date, String name, LocalDateTime fetchedAt) {
    this.date = date;
    this.name = name;
    this.fetchedAt = fetchedAt;
  }

  public LocalDate getDate() {
    return date;
  }

  public String getName() {
    return name;
  }

  public LocalDateTime getFetchedAt() {
    return fetchedAt;
  }
}
