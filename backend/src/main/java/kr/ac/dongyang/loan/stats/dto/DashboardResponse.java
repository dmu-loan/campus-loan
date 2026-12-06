package kr.ac.dongyang.loan.stats.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 관리자 대시보드 요약. week는 오늘을 포함한 최근 7일의 승인 건수 */
public record DashboardResponse(
    LocalDateTime now,
    long todayApplications,
    long pendingApplications,
    long rentedLoans,
    long overdueLoans,
    long awaitingSettlement,
    Week week) {

  public record Week(List<DailyCount> daily, List<ItemCount> items) {}

  public record DailyCount(LocalDate date, long count) {}

  public record ItemCount(Long itemId, String title, long count) {}
}
