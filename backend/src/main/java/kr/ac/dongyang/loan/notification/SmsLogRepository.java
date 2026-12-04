package kr.ac.dongyang.loan.notification;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SmsLogRepository extends JpaRepository<SmsLog, Long> {

  /** 같은 대여에 같은 종류의 문자를 이미 보냈는지 */
  boolean existsByLoanIdAndType(Long loanId, SmsType type);
}
