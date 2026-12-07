package kr.ac.dongyang.loan.rental.dto;

import kr.ac.dongyang.loan.staff.Staff;

/** 담당 임원 (ID와 이름) */
public record StaffRef(Long id, String name) {

  public static StaffRef from(Staff staff) {
    return new StaffRef(staff.getId(), staff.getName());
  }
}
