package kr.ac.dongyang.loan.rental.dto;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RequestStatus;

/**
 * 승인 화면용 신청 상세. 목록 항목의 필드에 배정 가능한 고유번호, 담당 임원 목록, 예상 반납 기한, 수령 안내를 더합니다.
 *
 * <p>dueAt은 지금 승인하면 정해질 반납 기한이며, 운영하지 않을 때는 null입니다.
 */
public record AdminApplicationDetailResponse(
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
    String cancelReason,
    List<UnitRef> availableUnits,
    List<StaffRef> staffOptions,
    LocalDateTime dueAt,
    String pickupNote) {

  public static AdminApplicationDetailResponse of(
      RentalRequest r,
      List<UnitRef> availableUnits,
      List<StaffRef> staffOptions,
      LocalDateTime dueAt) {
    return new AdminApplicationDetailResponse(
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
        r.getCancelReason(),
        availableUnits,
        staffOptions,
        dueAt,
        r.getItem().getPickupNote());
  }
}
