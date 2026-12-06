package kr.ac.dongyang.loan.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import kr.ac.dongyang.loan.notification.SmsSender.SmsSendException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 발송 대기(PENDING) 문자를 업체로 보내고 결과를 기록합니다. 10초마다 실행합니다.
 *
 * <ul>
 *   <li>발송 설정이 없으면 아무것도 하지 않습니다 (대기로 남음).
 *   <li>기록된 지 1시간이 지난 문자는 늦은 안내가 되므로 보내지 않습니다.
 *   <li>반납 안내·연체 안내는 그사이 반납됐으면 보내지 않습니다.
 *   <li>문자마다 따로 커밋해, 한 건이 실패해도 나머지 결과는 남습니다.
 * </ul>
 *
 * <p>예약 작업은 스레드 하나에서 차례로 돌기 때문에 같은 문자를 두 번 보내지 않습니다 (서버 한 대 운영 기준).
 */
@Component
public class SmsDispatcher {

  private static final Logger log = LoggerFactory.getLogger(SmsDispatcher.class);
  private static final Duration MAX_DELAY = Duration.ofHours(1);
  private static final int BATCH = 50;

  private final Clock clock;
  private final SmsSender sender;
  private final SmsLogRepository logs;
  private final TransactionTemplate transaction;

  public SmsDispatcher(
      Clock clock, SmsSender sender, SmsLogRepository logs, TransactionTemplate transaction) {
    this.clock = clock;
    this.sender = sender;
    this.logs = logs;
    this.transaction = transaction;
  }

  @Scheduled(fixedDelay = 10_000, initialDelay = 10_000)
  public void dispatchPending() {
    if (!sender.enabled()) {
      return;
    }
    List<Long> pendingIds =
        transaction.execute(
            status -> logs.findPending(Limit.of(BATCH)).stream().map(SmsLog::getId).toList());
    for (Long id : pendingIds) {
      transaction.executeWithoutResult(status -> dispatch(id));
    }
  }

  private void dispatch(Long id) {
    SmsLog sms = logs.findById(id).orElseThrow();
    if (sms.getStatus() != SmsStatus.PENDING) {
      return;
    }
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    if (sms.getCreatedAt().plus(MAX_DELAY).isBefore(now)) {
      sms.markFailed("발송 시간이 지나 보내지 않음");
      return;
    }
    boolean reminder = sms.getType() == SmsType.DUE_REMINDER || sms.getType() == SmsType.OVERDUE;
    if (reminder && sms.getLoan().isReturned()) {
      sms.markFailed("이미 반납되어 보내지 않음");
      return;
    }
    try {
      sms.markSent(sender.send(sms.getPhone(), sms.getContent()), now);
    } catch (SmsSendException e) {
      log.warn("문자 #{} 발송 실패: {}", id, e.getMessage());
      sms.markFailed(e.getMessage());
    }
  }
}
