package kr.ac.dongyang.loan.global.audit;

import java.time.LocalDateTime;

/** 작업 이력 항목. 시스템이 한 작업이면 actor는 null */
public record AuditLogResponse(Long id, LocalDateTime happenedAt, String actor, String detail) {

  static AuditLogResponse from(AuditLog log) {
    return new AuditLogResponse(
        log.getId(),
        log.getCreatedAt(),
        AuditLog.SYSTEM.equals(log.getActor()) ? null : log.getActor(),
        log.getDetail());
  }
}
