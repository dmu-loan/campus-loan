package kr.ac.dongyang.loan.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import kr.ac.dongyang.loan.notification.SmsSender.SmsSendException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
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
 * <p>중복 발송 방지: 업체로 보내기 전에 SENDING으로 먼저 커밋하고, 보낸 뒤 새 트랜잭션에서 결과를 기록합니다. 결과 기록이 실패하거나 서버가 꺼져 SENDING으로
 * 남은 문자는 다시 보내지 않고, 서버가 켜질 때 FAILED로 정리합니다(실제로는 접수됐을 수 있음). 예약 작업은 스레드 하나에서 차례로 돌기 때문에 같은 문자를 동시에
 * 보내지 않습니다 (서버 한 대 운영 기준).
 */
@Component
public class SmsDispatcher {

  private static final Logger log = LoggerFactory.getLogger(SmsDispatcher.class);
  private static final Duration MAX_DELAY = Duration.ofHours(1);
  private static final int BATCH = 50;
  static final String INTERRUPTED = "발송 결과를 확인하지 못해 다시 보내지 않음";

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

  /** 보내는 도중 서버가 꺼져 SENDING으로 남은 문자를 정리합니다. 다시 보내면 중복 발송될 수 있어 FAILED로 둡니다. */
  @EventListener(ApplicationReadyEvent.class)
  public void closeInterrupted() {
    transaction.executeWithoutResult(
        status ->
            logs.findByStatus(SmsStatus.SENDING)
                .forEach(
                    sms -> {
                      log.warn("문자 #{}는 발송 결과를 확인하지 못해 다시 보내지 않습니다.", sms.getId());
                      sms.markFailed(INTERRUPTED);
                    }));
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
      Optional<Outgoing> outgoing = transaction.execute(status -> prepare(id));
      outgoing.ifPresent(this::send);
    }
  }

  /** 보낼 문자를 SENDING으로 바꿔 커밋합니다. 보내지 않을 문자는 여기서 FAILED로 끝냅니다. */
  private Optional<Outgoing> prepare(Long id) {
    SmsLog sms = logs.findById(id).orElseThrow();
    if (sms.getStatus() != SmsStatus.PENDING) {
      return Optional.empty();
    }
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    if (sms.getCreatedAt().plus(MAX_DELAY).isBefore(now)) {
      sms.markFailed("발송 시간이 지나 보내지 않음");
      return Optional.empty();
    }
    boolean reminder = sms.getType() == SmsType.DUE_REMINDER || sms.getType() == SmsType.OVERDUE;
    if (reminder && sms.getLoan().isReturned()) {
      sms.markFailed("이미 반납되어 보내지 않음");
      return Optional.empty();
    }
    sms.markSending();
    return Optional.of(new Outgoing(id, sms.getPhone(), sms.getContent()));
  }

  /** 트랜잭션 밖에서 업체로 보내고, 결과는 새 트랜잭션에서 기록합니다. */
  private void send(Outgoing sms) {
    String messageId = null;
    String error = null;
    try {
      messageId = sender.send(sms.phone(), sms.content());
    } catch (SmsSendException e) {
      error = e.getMessage();
    } catch (RuntimeException e) {
      error = "발송 중 오류: " + e.getMessage();
    }
    if (error != null) {
      log.warn("문자 #{} 발송 실패: {}", sms.id(), error);
    }
    String accepted = messageId;
    String reason = error;
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    transaction.executeWithoutResult(
        status -> {
          SmsLog row = logs.findById(sms.id()).orElseThrow();
          if (reason == null) {
            row.markSent(accepted, now);
          } else {
            row.markFailed(reason);
          }
        });
  }

  private record Outgoing(Long id, String phone, String content) {}
}
