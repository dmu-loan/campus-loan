-- 문자 발송 중(SENDING) 상태 추가
-- 업체로 보내기 전에 SENDING으로 먼저 커밋해, 보낸 뒤 결과 기록이 실패하거나 서버가 꺼져도
-- 같은 문자를 다시 보내지 않게 합니다. SENDING으로 남은 문자는 서버가 다시 켜질 때 FAILED로 정리합니다.
ALTER TABLE sms_log DROP CHECK ck_sms_log_status;
ALTER TABLE sms_log
    MODIFY status VARCHAR(10) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / SENDING / SENT(업체 접수) / FAILED';
ALTER TABLE sms_log
    ADD CONSTRAINT ck_sms_log_status CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED'));
