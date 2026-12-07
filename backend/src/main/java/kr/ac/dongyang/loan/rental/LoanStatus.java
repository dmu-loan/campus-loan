package kr.ac.dongyang.loan.rental;

/** 대여 상태. DB에 저장하지 않고 반납 시각·기한·반환 여부로 계산합니다. */
public enum LoanStatus {
  /** 대여 중 (기한 전) */
  RENTED,
  /** 기한이 지났는데 반납하지 않음 */
  OVERDUE,
  /** 반납했지만 보증금·학생증을 아직 돌려주지 않음 */
  AWAITING_SETTLEMENT,
  /** 반납과 반환이 모두 끝남 */
  COMPLETED
}
