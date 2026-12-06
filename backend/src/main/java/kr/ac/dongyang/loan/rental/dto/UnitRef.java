package kr.ac.dongyang.loan.rental.dto;

import kr.ac.dongyang.loan.item.Unit;

/** 고유번호 (ID와 번호) */
public record UnitRef(Long id, String code) {

  public static UnitRef from(Unit unit) {
    return new UnitRef(unit.getId(), unit.getCode());
  }
}
