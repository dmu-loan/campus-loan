package kr.ac.dongyang.loan.stats.dto;

import java.util.List;

/** 이용 통계 */
public record StatsResponse(
    Summary summary,
    List<Bucket> trend,
    List<Bucket> byItem,
    List<Bucket> byWeekday,
    List<Bucket> byHour) {

  /**
   * averageMinutes·late·lateRate는 반납된 건 기준. 반납된 건이 없으면 averageMinutes·lateRate는 null
   *
   * @param lateRate 지각률(%), 소수 첫째 자리까지
   */
  public record Summary(
      long approved,
      Long averageMinutes,
      long unreturned,
      long awaitingSettlement,
      long late,
      Double lateRate) {}

  public record Bucket(String label, long count) {}
}
