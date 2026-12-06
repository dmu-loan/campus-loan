package kr.ac.dongyang.loan.policy.dto;

import java.time.LocalDate;
import kr.ac.dongyang.loan.policy.Closure;

/** 대여 중단 기간. startsOn ~ endsOn 모두 휴무 (양쪽 날짜 포함) */
public record ClosureResponse(Long id, LocalDate startsOn, LocalDate endsOn, String reason) {

  public static ClosureResponse from(Closure closure) {
    return new ClosureResponse(
        closure.getId(), closure.getStartDate(), closure.getEndDate(), closure.getReason());
  }
}
