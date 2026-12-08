package kr.ac.dongyang.loan.global.audit;

/** 작업 이력(audit_log.action)에 남기는 작업 종류 */
public enum AuditAction {
  APPLICATION_APPROVE,
  APPLICATION_CANCEL,
  LOAN_RETURN,
  LOAN_SETTLE,
  LOAN_LATE_FIX,
  AUTO_SUSPEND,
  ITEM_CREATE,
  ITEM_UPDATE,
  ITEM_DELETE,
  ITEM_IMAGE,
  UNIT_CREATE,
  UNIT_UPDATE,
  UNIT_DELETE
}
