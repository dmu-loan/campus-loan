package kr.ac.dongyang.loan.policy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;

/**
 * 정기 운영 시간. 항상 id = 1인 한 행만 씁니다 (V1__init.sql에서 기본값 입력).
 *
 * <p>openDays는 운영 요일 숫자를 이어 붙인 문자열입니다 (월=1 ~ 일=7, 예: "12345").
 */
@Entity
@Table(name = "operating_policy")
public class OperatingPolicy {

  public static final int SINGLETON_ID = 1;

  @Id private Integer id;

  @Column(name = "open_days", nullable = false, length = 7)
  private String openDays;

  @Column(name = "opens_at", nullable = false)
  private LocalTime opensAt;

  @Column(name = "closes_at", nullable = false)
  private LocalTime closesAt;

  @Column(name = "apply_cutoff", nullable = false)
  private LocalTime applyCutoff;

  protected OperatingPolicy() {}

  /** 운영 시간 변경. 값 검사는 서비스에서 합니다 (DB 제약도 같은 조건을 확인). */
  public void update(
      String openDays, LocalTime opensAt, LocalTime closesAt, LocalTime applyCutoff) {
    this.openDays = openDays;
    this.opensAt = opensAt;
    this.closesAt = closesAt;
    this.applyCutoff = applyCutoff;
  }

  public Integer getId() {
    return id;
  }

  public String getOpenDays() {
    return openDays;
  }

  public LocalTime getOpensAt() {
    return opensAt;
  }

  public LocalTime getClosesAt() {
    return closesAt;
  }

  public LocalTime getApplyCutoff() {
    return applyCutoff;
  }
}
