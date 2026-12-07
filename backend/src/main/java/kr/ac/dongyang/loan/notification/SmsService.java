package kr.ac.dongyang.loan.notification;

import kr.ac.dongyang.loan.rental.Loan;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학생 문자를 발송 대기(PENDING)로 기록합니다.
 *
 * <p>승인·반납과 같은 트랜잭션에서 기록하므로, 처리가 취소되면 문자도 남지 않습니다. 실제 발송은 기록이 저장된 뒤 따로 처리합니다.
 */
@Service
public class SmsService {

  private final SmsLogRepository logs;

  public SmsService(SmsLogRepository logs) {
    this.logs = logs;
  }

  /** 같은 대여에 같은 종류의 문자는 한 번만 기록합니다. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void queue(Loan loan, SmsType type) {
    if (logs.existsByLoanIdAndType(loan.getId(), type)) {
      return;
    }
    logs.save(new SmsLog(loan, type, loan.getRequest().getPhone(), SmsMessages.of(type, loan)));
  }
}
