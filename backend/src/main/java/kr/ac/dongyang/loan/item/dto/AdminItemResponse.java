package kr.ac.dongyang.loan.item.dto;

import java.util.List;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.UnitStatus;

/** 관리자 물품 하나. total = available + rented + disabled */
public record AdminItemResponse(
    Long id,
    String title,
    String imageUrl,
    boolean nextDay,
    String pickupNote,
    int displayOrder,
    long total,
    long available,
    long rented,
    long disabled,
    List<AdminUnitResponse> units) {

  public static AdminItemResponse of(Item item, boolean hasImage, List<AdminUnitResponse> units) {
    return new AdminItemResponse(
        item.getId(),
        item.getName(),
        hasImage ? "/api/items/" + item.getId() + "/image" : null,
        item.getReturnPolicy() == ReturnPolicy.NEXT_DAY,
        item.getPickupNote(),
        item.getDisplayOrder(),
        units.size(),
        count(units, UnitStatus.AVAILABLE),
        count(units, UnitStatus.RENTED),
        count(units, UnitStatus.DISABLED),
        units);
  }

  private static long count(List<AdminUnitResponse> units, UnitStatus status) {
    return units.stream().filter(u -> u.status() == status).count();
  }
}
