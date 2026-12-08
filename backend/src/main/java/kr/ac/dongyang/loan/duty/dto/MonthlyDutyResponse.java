package kr.ac.dongyang.loan.duty.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 월별 당직표.
 *
 * @param sheetConnected 당직표 시트가 연결돼 있는지. false면 monthAvailable도 false, days는 빈 배열
 * @param monthAvailable 연결된 시트에 그 달 탭이 있는지. false면 days는 빈 배열
 */
public record MonthlyDutyResponse(
    String month, boolean sheetConnected, boolean monthAvailable, List<Day> days) {

  public record Day(LocalDate date, List<Slot> slots) {}

  /** staffId: 시트의 이름과 같은 활동 중인 임원 ID, 없으면 null */
  public record Slot(String label, Long staffId, String name) {}
}
