package kr.ac.dongyang.loan.borrower.dto;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.dongyang.loan.borrower.RestrictionAction;
import kr.ac.dongyang.loan.rental.LoanStatus;

/** 학생 이력. loans와 suspensionHistory는 최근 기록부터입니다. */
public record BorrowerDetailResponse(
    String studentNo,
    String name,
    int lateCount,
    boolean suspended,
    List<LoanHistory> loans,
    List<SuspensionHistory> suspensionHistory) {

  public record LoanHistory(
      Long id,
      String itemTitle,
      List<String> unitCodes,
      LocalDateTime issuedAt,
      LocalDateTime dueAt,
      LocalDateTime returnedAt,
      boolean late,
      LoanStatus status) {}

  /** actor는 처리한 임원 이름. 자동 처리면 null */
  public record SuspensionHistory(
      LocalDateTime happenedAt, RestrictionAction action, String reason, String actor) {}
}
