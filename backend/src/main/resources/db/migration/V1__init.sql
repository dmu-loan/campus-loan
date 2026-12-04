-- 빌려드립니다 초기 스키마 (MySQL 8.4)
-- 기획서 DB 설계 16개 테이블 + borrower.late_count, item.pickup_note
-- 모든 시각은 Asia/Seoul 기준으로 저장합니다.

-- ---------------------------------------------------------------
-- 임원·인증·설정·감사
-- ---------------------------------------------------------------

CREATE TABLE staff (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '임원 ID',
    name       VARCHAR(50) NOT NULL COMMENT '임원 이름',
    position   VARCHAR(30) NULL COMMENT '직급 (관리자 화면에서만 표시)',
    phone      VARCHAR(20) NULL COMMENT '당직 전화번호',
    active     BOOLEAN     NOT NULL DEFAULT TRUE COMMENT '활동 여부 (비활성화해도 대여 기록은 보존)',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 시각',
    PRIMARY KEY (id)
) COMMENT '총학생회 임원';

CREATE TABLE admin_account (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '계정 ID',
    staff_id      BIGINT       NULL COMMENT '임원 ID (최초 마스터 계정은 NULL)',
    username      VARCHAR(50)  NOT NULL COMMENT '로그인 ID',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 비밀번호',
    role          VARCHAR(10)  NOT NULL COMMENT 'MASTER / ADMIN',
    session_key   CHAR(36)     NOT NULL COMMENT '세션 무효화 키 (비밀번호를 바꾸면 새 값으로 교체)',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 시각',
    PRIMARY KEY (id),
    CONSTRAINT uk_admin_account_username UNIQUE (username),
    CONSTRAINT uk_admin_account_staff UNIQUE (staff_id),
    CONSTRAINT fk_admin_account_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT ck_admin_account_role CHECK (role IN ('MASTER', 'ADMIN'))
) COMMENT '관리자 계정';

CREATE TABLE app_setting (
    setting_key   VARCHAR(64)  NOT NULL COMMENT '설정 키 (duty_sheet_id, use_holidays)',
    setting_value VARCHAR(255) NOT NULL COMMENT '설정 값',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '변경 시각',
    PRIMARY KEY (setting_key)
) COMMENT '앱 설정';

CREATE TABLE audit_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '이력 ID',
    actor      VARCHAR(50)  NOT NULL COMMENT '처리 계정 (자동 처리는 system)',
    action     VARCHAR(32)  NOT NULL COMMENT '작업 종류',
    detail     VARCHAR(600) NOT NULL COMMENT '작업 상세',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '작업 시각',
    PRIMARY KEY (id),
    INDEX idx_audit_log_created (created_at)
) COMMENT '작업 이력';

-- ---------------------------------------------------------------
-- 품목·실물·이미지
-- ---------------------------------------------------------------

CREATE TABLE item (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '품목 ID',
    name          VARCHAR(80)  NOT NULL COMMENT '품목명',
    return_policy VARCHAR(16)  NOT NULL COMMENT 'SAME_DAY 당일 반납 / NEXT_DAY 다음 운영일 반납',
    pickup_note   VARCHAR(200) NULL COMMENT '수령 안내',
    display_order INT          NOT NULL DEFAULT 0 COMMENT '화면 정렬 순서',
    retired_at    DATETIME     NULL COMMENT '삭제(숨김) 시각',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 시각',
    PRIMARY KEY (id),
    CONSTRAINT ck_item_return_policy CHECK (return_policy IN ('SAME_DAY', 'NEXT_DAY'))
) COMMENT '품목';

CREATE TABLE unit (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '실물 ID',
    item_id    BIGINT      NOT NULL COMMENT '품목 ID',
    code       VARCHAR(32) NOT NULL COMMENT '고유번호 (자동 생성 시 {품목ID}-{순번})',
    status     VARCHAR(12) NOT NULL DEFAULT 'AVAILABLE' COMMENT 'AVAILABLE / RENTED / DISABLED',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 시각',
    PRIMARY KEY (id),
    CONSTRAINT uk_unit_code UNIQUE (code),
    CONSTRAINT fk_unit_item FOREIGN KEY (item_id) REFERENCES item (id),
    CONSTRAINT ck_unit_status CHECK (status IN ('AVAILABLE', 'RENTED', 'DISABLED')),
    INDEX idx_unit_item_status (item_id, status)
) COMMENT '개별 물품 (고유번호)';

CREATE TABLE item_image (
    item_id      BIGINT      NOT NULL COMMENT '품목 ID (품목당 사진 하나)',
    content_type VARCHAR(50) NOT NULL COMMENT '이미지 형식 (image/png 등)',
    data         LONGBLOB    NOT NULL COMMENT '이미지 데이터',
    updated_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '변경 시각',
    PRIMARY KEY (item_id),
    CONSTRAINT fk_item_image_item FOREIGN KEY (item_id) REFERENCES item (id) ON DELETE CASCADE
) COMMENT '품목 사진';

-- ---------------------------------------------------------------
-- 신청·대여·반납
-- ---------------------------------------------------------------

CREATE TABLE borrower (
    student_no VARCHAR(8) NOT NULL COMMENT '학번',
    late_count INT        NOT NULL DEFAULT 0 COMMENT '누적 연체 횟수',
    suspended  BOOLEAN    NOT NULL DEFAULT FALSE COMMENT '이용 제한 여부',
    created_at DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '첫 신청 시각',
    PRIMARY KEY (student_no),
    CONSTRAINT ck_borrower_late_count CHECK (late_count >= 0)
) COMMENT '신청자 (학번)';

CREATE TABLE rental_request (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '신청 ID',
    request_token VARCHAR(40)  NOT NULL COMMENT '중복 제출 방지 토큰 (UUID)',
    student_no    VARCHAR(8)   NOT NULL COMMENT '신청 학번',
    item_id       BIGINT       NOT NULL COMMENT '신청 품목',
    name          VARCHAR(50)  NOT NULL COMMENT '신청 당시 이름',
    phone         VARCHAR(20)  NOT NULL COMMENT '신청 당시 연락처',
    faculty       VARCHAR(64)  NOT NULL COMMENT '학부',
    department    VARCHAR(64)  NOT NULL COMMENT '학과',
    status        VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / CANCELED',
    cancel_reason VARCHAR(180) NULL COMMENT '취소 사유',
    consent_at    DATETIME     NOT NULL COMMENT '개인정보 동의 시각',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '신청 시각',
    PRIMARY KEY (id),
    CONSTRAINT uk_rental_request_token UNIQUE (request_token),
    CONSTRAINT fk_rental_request_borrower FOREIGN KEY (student_no) REFERENCES borrower (student_no),
    CONSTRAINT fk_rental_request_item FOREIGN KEY (item_id) REFERENCES item (id),
    CONSTRAINT ck_rental_request_status CHECK (status IN ('PENDING', 'APPROVED', 'CANCELED')),
    INDEX idx_rental_request_status_created (status, created_at)
) COMMENT '대여 신청';

CREATE TABLE loan (
    id                    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '대여 ID',
    request_id            BIGINT       NOT NULL COMMENT '신청 ID (신청당 대여 하나)',
    staff_id              BIGINT       NOT NULL COMMENT '담당 임원',
    issued_at             DATETIME     NOT NULL COMMENT '지급(승인) 시각',
    due_at                DATETIME     NOT NULL COMMENT '반납 기한 (승인 때 계산해 고정)',
    returned_at           DATETIME     NULL COMMENT '실제 반납 시각',
    late                  BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '연체 여부',
    deposit_received      BOOLEAN      NOT NULL COMMENT '보증금 수령',
    student_card_received BOOLEAN      NOT NULL COMMENT '학생증 수령',
    deposit_returned      BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '보증금 반환',
    student_card_returned BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '학생증 반환',
    exception_reason      VARCHAR(180) NULL COMMENT '보증금·학생증 미수령 사유',
    memo                  VARCHAR(500) NOT NULL DEFAULT '' COMMENT '관리자 비고',
    PRIMARY KEY (id),
    CONSTRAINT uk_loan_request UNIQUE (request_id),
    CONSTRAINT fk_loan_request FOREIGN KEY (request_id) REFERENCES rental_request (id),
    CONSTRAINT fk_loan_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    INDEX idx_loan_issued (issued_at),
    INDEX idx_loan_returned_due (returned_at, due_at)
) COMMENT '대여 기록';

CREATE TABLE loan_unit (
    loan_id BIGINT NOT NULL COMMENT '대여 ID',
    unit_id BIGINT NOT NULL COMMENT '실물 ID',
    PRIMARY KEY (loan_id, unit_id),
    CONSTRAINT fk_loan_unit_loan FOREIGN KEY (loan_id) REFERENCES loan (id),
    CONSTRAINT fk_loan_unit_unit FOREIGN KEY (unit_id) REFERENCES unit (id)
) COMMENT '대여별 고유번호 배정';

-- ---------------------------------------------------------------
-- 운영·휴무
-- ---------------------------------------------------------------

CREATE TABLE operating_policy (
    id           INT        NOT NULL DEFAULT 1 COMMENT '항상 1 (한 행만 사용)',
    open_days    VARCHAR(7) NOT NULL COMMENT '운영 요일 (월=1 ~ 일=7, 예: 12345)',
    opens_at     TIME       NOT NULL COMMENT '운영 시작',
    closes_at    TIME       NOT NULL COMMENT '운영 종료 (당일 반납 기한)',
    apply_cutoff TIME       NOT NULL COMMENT '당일 반납 물품 신청 마감',
    PRIMARY KEY (id),
    CONSTRAINT ck_operating_policy_single CHECK (id = 1),
    CONSTRAINT ck_operating_policy_hours CHECK (opens_at < closes_at),
    CONSTRAINT ck_operating_policy_cutoff CHECK (apply_cutoff BETWEEN opens_at AND closes_at)
) COMMENT '정기 운영 시간';

CREATE TABLE closure (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '휴무 ID',
    start_date DATE         NOT NULL COMMENT '시작일',
    end_date   DATE         NOT NULL COMMENT '종료일 (시작일 포함 이후)',
    reason     VARCHAR(180) NOT NULL COMMENT '사유',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록 시각',
    PRIMARY KEY (id),
    CONSTRAINT ck_closure_dates CHECK (end_date >= start_date),
    INDEX idx_closure_dates (start_date, end_date)
) COMMENT '대여 중단 기간 (시험기간·임시 휴무)';

CREATE TABLE holiday (
    holiday_date DATE        NOT NULL COMMENT '공휴일 날짜',
    name         VARCHAR(50) NOT NULL COMMENT '공휴일 이름',
    fetched_at   DATETIME    NOT NULL COMMENT '공공데이터포털 API 조회 시각',
    PRIMARY KEY (holiday_date)
) COMMENT '공휴일';

-- ---------------------------------------------------------------
-- 이용 제한·문자
-- ---------------------------------------------------------------

CREATE TABLE restriction_history (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '이력 ID',
    student_no VARCHAR(8)   NOT NULL COMMENT '학번',
    action     VARCHAR(16)  NOT NULL COMMENT 'SUSPEND / RELEASE / LATE_FIX / LATE_COUNT',
    reason     VARCHAR(180) NOT NULL COMMENT '처리 사유',
    actor_id   BIGINT       NULL COMMENT '처리 관리자 (NULL이면 자동 처리)',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '처리 시각',
    PRIMARY KEY (id),
    CONSTRAINT fk_restriction_history_borrower FOREIGN KEY (student_no) REFERENCES borrower (student_no),
    CONSTRAINT fk_restriction_history_actor FOREIGN KEY (actor_id) REFERENCES admin_account (id),
    CONSTRAINT ck_restriction_history_action CHECK (action IN ('SUSPEND', 'RELEASE', 'LATE_FIX', 'LATE_COUNT')),
    INDEX idx_restriction_history_student (student_no, created_at)
) COMMENT '이용 제한·연체 변경 이력';

CREATE TABLE sms_log (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '발송 ID',
    loan_id             BIGINT       NOT NULL COMMENT '대여 ID',
    type                VARCHAR(20)  NOT NULL COMMENT 'APPROVED / DUE_REMINDER / RETURNED / OVERDUE',
    phone               VARCHAR(20)  NOT NULL COMMENT '발송 당시 번호',
    content             VARCHAR(500) NOT NULL COMMENT '문자 내용',
    status              VARCHAR(10)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / SENT / FAILED',
    provider_message_id VARCHAR(64)  NULL COMMENT 'SOLAPI 메시지 ID',
    error_message       VARCHAR(255) NULL COMMENT '실패 사유',
    sent_at             DATETIME     NULL COMMENT '발송 시각',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '기록 시각',
    PRIMARY KEY (id),
    CONSTRAINT uk_sms_log_loan_type UNIQUE (loan_id, type),
    CONSTRAINT fk_sms_log_loan FOREIGN KEY (loan_id) REFERENCES loan (id),
    CONSTRAINT ck_sms_log_type CHECK (type IN ('APPROVED', 'DUE_REMINDER', 'RETURNED', 'OVERDUE')),
    CONSTRAINT ck_sms_log_status CHECK (status IN ('PENDING', 'SENT', 'FAILED'))
) COMMENT '문자 발송 기록';

-- ---------------------------------------------------------------
-- 기본값
-- ---------------------------------------------------------------

-- 평일 09:00~17:00 운영, 당일 반납 물품은 16:30까지 신청
INSERT INTO operating_policy (id, open_days, opens_at, closes_at, apply_cutoff)
VALUES (1, '12345', '09:00:00', '17:00:00', '16:30:00');

INSERT INTO app_setting (setting_key, setting_value)
VALUES ('use_holidays', 'true');
