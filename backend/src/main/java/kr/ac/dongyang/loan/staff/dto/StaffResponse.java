package kr.ac.dongyang.loan.staff.dto;

import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;

/** 임원 하나. 계정이 없거나 해제됐으면 username·role이 null */
public record StaffResponse(
    Long id,
    String name,
    String position,
    String phone,
    boolean active,
    String username,
    Role role) {

  public static StaffResponse of(Staff staff, AdminAccount account) {
    boolean hasAccount = account != null && !account.isRevoked();
    return new StaffResponse(
        staff.getId(),
        staff.getName(),
        staff.getPosition(),
        staff.getPhone(),
        staff.isActive(),
        hasAccount ? account.getUsername() : null,
        hasAccount ? account.getRole() : null);
  }
}
