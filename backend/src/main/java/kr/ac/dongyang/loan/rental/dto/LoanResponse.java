package kr.ac.dongyang.loan.rental.dto;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanStatus;
import kr.ac.dongyang.loan.rental.RentalRequest;

/** 관리자 대여 목록·상세 항목 */
public record LoanResponse(
    Long id,
    LoanStatus status,
    boolean late,
    Long applicationId,
    String studentNo,
    String name,
    String phone,
    Long itemId,
    String itemTitle,
    List<UnitRef> units,
    StaffRef staff,
    LocalDateTime issuedAt,
    LocalDateTime dueAt,
    LocalDateTime returnedAt,
    boolean depositReceived,
    boolean cardReceived,
    boolean depositReturned,
    boolean cardReturned,
    String exceptionReason,
    String memo) {

  public static LoanResponse of(Loan loan, LocalDateTime now) {
    RentalRequest r = loan.getRequest();
    return new LoanResponse(
        loan.getId(),
        loan.status(now),
        loan.isLate(),
        r.getId(),
        r.getBorrower().getStudentNo(),
        r.getName(),
        r.getPhone(),
        r.getItem().getId(),
        r.getItem().getName(),
        loan.getUnits().stream()
            .map(UnitRef::from)
            .sorted(Comparator.comparing(UnitRef::id))
            .toList(),
        StaffRef.from(loan.getStaff()),
        loan.getIssuedAt(),
        loan.getDueAt(),
        loan.getReturnedAt(),
        loan.isDepositReceived(),
        loan.isStudentCardReceived(),
        loan.isDepositReturned(),
        loan.isStudentCardReturned(),
        loan.getExceptionReason(),
        loan.getMemo());
  }
}
