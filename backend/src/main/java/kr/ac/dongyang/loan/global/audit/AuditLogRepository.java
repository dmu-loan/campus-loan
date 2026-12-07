package kr.ac.dongyang.loan.global.audit;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

  /** 최근 작업 이력 (기본 200건, 최대 500건) */
  List<AuditLog> findByOrderByIdDesc(Limit limit);
}
