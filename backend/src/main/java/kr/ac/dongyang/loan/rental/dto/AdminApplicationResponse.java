package kr.ac.dongyang.loan.rental.dto;

import java.time.LocalDateTime;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RequestStatus;

/** 관리자 신청 목록 항목 */
public record AdminApplicationResponse(
    Long id,
    RequestStatus status,
    String studentNo,
    String name,
    String phone,
    String faculty,
    String department,
    Long itemId,
    String itemTitle,
    LocalDateTime createdAt,
    String cancelReason) {

  public static AdminApplicationResponse from(RentalRequest r) {
    return new AdminApplicationResponse(
        r.getId(),
        r.getStatus(),
        r.getBorrower().getStudentNo(),
        r.getName(),
        r.getPhone(),
        r.getFaculty(),
        r.getDepartment(),
        r.getItem().getId(),
        r.getItem().getName(),
        r.getCreatedAt(),
        r.getCancelReason());
  }
}
