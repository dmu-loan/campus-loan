package kr.ac.dongyang.loan.notification;

/** 문자 발송 상태 */
public enum SmsStatus {
  /** 발송 대기 */
  PENDING,
  /** 업체로 보내는 중. 결과를 기록하기 전에 서버가 꺼졌으면 다시 보내지 않고 FAILED로 정리합니다. */
  SENDING,
  /** 업체(SOLAPI)가 접수함 (statusCode 2000). 휴대폰 도착 여부는 확인하지 않습니다. */
  SENT,
  /** 실패했거나 보내지 않기로 함 */
  FAILED
}
