package kr.ac.dongyang.loan.rental.dto;

/**
 * 반납·반환 때 이번에 돌려주는 보증금·학생증. 보내지 않은 항목은 false로 봅니다.
 *
 * <p>대여 때 받지 않은 항목은 true로 보내도 무시합니다.
 */
public record SettlementRequest(Boolean depositReturned, Boolean cardReturned) {

  public boolean deposit() {
    return Boolean.TRUE.equals(depositReturned);
  }

  public boolean card() {
    return Boolean.TRUE.equals(cardReturned);
  }
}
