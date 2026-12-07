package kr.ac.dongyang.loan.auth.dto;

import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;

/** 로그인한 관리자 정보. 최초 마스터 계정은 임원과 연결되지 않아 staffId, name이 null입니다. */
public record MeResponse(Long staffId, String name, String username, Role role) {

  public static MeResponse from(AdminAccount account) {
    Staff staff = account.getStaff();
    return new MeResponse(
        staff == null ? null : staff.getId(),
        staff == null ? null : staff.getName(),
        account.getUsername(),
        account.getRole());
  }
}
