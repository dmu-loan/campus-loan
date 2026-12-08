package kr.ac.dongyang.loan.item.dto;

import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitStatus;

/** 고유번호 하나. hasHistory가 true면 삭제할 수 없고 사용 불가로만 바꿀 수 있습니다. */
public record AdminUnitResponse(Long id, String code, UnitStatus status, boolean hasHistory) {

  public static AdminUnitResponse of(Unit unit, boolean hasHistory) {
    return new AdminUnitResponse(unit.getId(), unit.getCode(), unit.getStatus(), hasHistory);
  }
}
