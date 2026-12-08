package kr.ac.dongyang.loan.duty.dto;

import java.time.LocalDate;
import java.util.List;

/** 학생용 오늘 당직. 임원 이름·직급은 내려주지 않습니다. */
public record TodayDutyResponse(LocalDate date, List<Contact> slots) {

  /** label: 당직자 A, 당직자 B … / phone: tel: 링크에만 씀 */
  public record Contact(String label, String phone) {}
}
