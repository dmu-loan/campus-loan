package kr.ac.dongyang.loan.notification;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SmsLogRepository extends JpaRepository<SmsLog, Long> {

  /** 같은 대여에 같은 종류의 문자를 이미 보냈는지 */
  boolean existsByLoanIdAndType(Long loanId, SmsType type);

  /** 발송 대기 문자, 오래된 것부터 (대여·신청을 함께 읽음) */
  @Query(
      "select s from SmsLog s join fetch s.loan l join fetch l.request"
          + " where s.status = kr.ac.dongyang.loan.notification.SmsStatus.PENDING order by s.id")
  List<SmsLog> findPending(Limit limit);

  /** 서버가 다시 켜질 때 SENDING으로 남은 문자 (보내는 도중 꺼진 경우) */
  List<SmsLog> findByStatus(SmsStatus status);
}
