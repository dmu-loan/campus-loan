package kr.ac.dongyang.loan.notification;

/** 문자 발송 업체 연동. 테스트에서는 가짜로 바꿉니다. */
public interface SmsSender {

  /** 발송 설정(키·발신 번호)이 있는지. 없으면 문자를 보내지 않고 대기로 둡니다. */
  boolean enabled();

  /**
   * @return 업체 메시지 ID (업체가 접수한 경우에만 돌려줌)
   * @throws SmsSendException 업체가 거절했거나, 연결에 실패했거나, 접수 응답 형식이 아닐 때
   */
  String send(String to, String text);

  class SmsSendException extends RuntimeException {
    public SmsSendException(String message) {
      super(message);
    }
  }
}
