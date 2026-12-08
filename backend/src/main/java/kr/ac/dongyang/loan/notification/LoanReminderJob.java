package kr.ac.dongyang.loan.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;
import kr.ac.dongyang.loan.policy.OperatingPolicy;
import kr.ac.dongyang.loan.policy.OperatingPolicyRepository;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 1분마다 반납하지 않은 대여를 보고 반납 안내·연체 안내를 발송 대기열에 넣습니다.
 *
 * <ul>
 *   <li>반납 안내: 당일 반납은 기한 1시간 전, 다음 운영일 반납은 반납일의 운영 시작 시각. 기한이 지나면 넣지 않습니다.
 *   <li>승인 시각이 이미 안내 시각을 지났으면 반납 안내는 넣지 않습니다 (승인 문자에 기한이 있음).
 *   <li>연체 안내: 기한 직후.
 *   <li>같은 대여·같은 종류는 한 번만 들어갑니다 ({@link SmsService#queue}).
 * </ul>
 */
@Component
public class LoanReminderJob {

  private final Clock clock;
  private final LoanRepository loans;
  private final OperatingPolicyRepository policies;
  private final SmsService sms;

  public LoanReminderJob(
      Clock clock, LoanRepository loans, OperatingPolicyRepository policies, SmsService sms) {
    this.clock = clock;
    this.loans = loans;
    this.policies = policies;
    this.sms = sms;
  }

  @Scheduled(cron = "0 * * * * *", zone = "Asia/Seoul")
  @Transactional
  public void queueDueMessages() {
    LocalDateTime now = LocalDateTime.now(clock);
    LocalTime opensAt =
        policies
            .findById(OperatingPolicy.SINGLETON_ID)
            .map(OperatingPolicy::getOpensAt)
            .orElse(LocalTime.of(9, 0));
    for (Loan loan : loans.findUnreturned()) {
      if (loan.isOverdue(now)) {
        sms.queue(loan, SmsType.OVERDUE);
        continue;
      }
      reminderAt(loan, opensAt)
          .filter(at -> !now.isBefore(at) && loan.getIssuedAt().isBefore(at))
          .ifPresent(at -> sms.queue(loan, SmsType.DUE_REMINDER));
    }
  }

  /**
   * 반납 안내 시각. 승인일과 반납일이 같으면 당일 반납(기한 1시간 전), 다르면 다음 운영일 반납(반납일 운영 시작 시각)입니다. 물품의 반납 방식이 나중에 바뀌어도 이미
   * 정해진 기한으로 판단합니다.
   */
  static Optional<LocalDateTime> reminderAt(Loan loan, LocalTime opensAt) {
    LocalDateTime due = loan.getDueAt();
    boolean sameDay = due.toLocalDate().equals(loan.getIssuedAt().toLocalDate());
    LocalDateTime at = sameDay ? due.minusHours(1) : due.toLocalDate().atTime(opensAt);
    return at.isBefore(due) ? Optional.of(at) : Optional.empty();
  }
}
