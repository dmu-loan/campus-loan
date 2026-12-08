package kr.ac.dongyang.loan.policy.dto;

import java.time.LocalDate;
import kr.ac.dongyang.loan.policy.Holiday;

public record HolidayResponse(LocalDate date, String name) {

  public static HolidayResponse from(Holiday holiday) {
    return new HolidayResponse(holiday.getDate(), holiday.getName());
  }
}
