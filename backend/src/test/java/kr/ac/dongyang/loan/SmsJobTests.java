package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.notification.LoanReminderJob;
import kr.ac.dongyang.loan.notification.SmsDispatcher;
import kr.ac.dongyang.loan.notification.SmsLog;
import kr.ac.dongyang.loan.notification.SmsLogRepository;
import kr.ac.dongyang.loan.notification.SmsSender;
import kr.ac.dongyang.loan.notification.SmsService;
import kr.ac.dongyang.loan.notification.SmsStatus;
import kr.ac.dongyang.loan.notification.SmsType;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;

/** 반납 안내·연체 안내 예약과 문자 발송 (예약 작업은 꺼져 있어 직접 호출) */
@Import({TestcontainersConfiguration.class, MutableClock.Config.class, SmsJobTests.FakeSms.class})
@SpringBootTest
@Transactional
class SmsJobTests {

  @Autowired MutableClock clock;
  @Autowired LoanReminderJob reminderJob;
  @Autowired SmsDispatcher dispatcher;
  @Autowired SmsService smsService;
  @Autowired FakeSmsSender sender;
  @Autowired SmsLogRepository smsRepository;
  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RentalRequestRepository requestRepository;
  @Autowired LoanRepository loanRepository;
  @Autowired StaffRepository staffRepository;

  Staff staff;
  Item umbrella;
  int seq;

  @BeforeEach
  void setUp() {
    sender.reset();
    staff = staffRepository.save(new Staff("담당 임원 A", null, "01012345678"));
    umbrella = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
  }

  @Test
  void 다음_운영일_반납은_반납일_운영_시작_시각에_반납_안내를_한_번만_넣는다() {
    Loan loan = loan(at(12, 9, 14, 30), at(12, 10, 17, 0));

    runReminderAt(at(12, 10, 8, 59));
    assertThat(types(loan)).isEmpty();
    runReminderAt(at(12, 10, 9, 0));
    runReminderAt(at(12, 10, 9, 1));
    assertThat(types(loan)).containsExactly(SmsType.DUE_REMINDER);
    assertThat(smsRepository.findAll().get(0).getContent()).contains("12월 10일(목) 17:00");
  }

  @Test
  void 당일_반납은_기한_1시간_전이고_그_뒤에_승인했으면_반납_안내를_넣지_않는다() {
    Loan early = loan(at(12, 9, 10, 0), at(12, 9, 17, 0));
    Loan late = loan(at(12, 9, 16, 30), at(12, 9, 17, 0));

    runReminderAt(at(12, 9, 16, 40));

    assertThat(types(early)).containsExactly(SmsType.DUE_REMINDER);
    assertThat(types(late)).isEmpty();
  }

  @Test
  void 기한이_지나면_연체_안내만_넣고_반납된_대여는_건너뛴다() {
    Loan overdue = loan(at(12, 9, 10, 0), at(12, 9, 17, 0));
    Loan returned = loan(at(12, 9, 10, 0), at(12, 9, 17, 0));
    returned.markReturned(at(12, 9, 16, 0), true, true);

    runReminderAt(at(12, 9, 17, 1));

    assertThat(types(overdue)).containsExactly(SmsType.OVERDUE);
    assertThat(types(returned)).isEmpty();
  }

  @Test
  void 대기_문자를_보내고_성공과_실패를_기록한다() {
    clock.set(at(12, 9, 10, 0));
    Loan ok = loan(at(12, 9, 10, 0), at(12, 10, 17, 0));
    Loan fail = loan(at(12, 9, 10, 0), at(12, 10, 17, 0));
    smsService.queue(ok, SmsType.APPROVED);
    smsService.queue(fail, SmsType.APPROVED);
    sender.failFor(fail.getRequest().getPhone() + "|" + fail.getId());

    dispatcher.dispatchPending();

    SmsLog sent = log(ok, SmsType.APPROVED);
    assertThat(sent.getStatus()).isEqualTo(SmsStatus.SENT);
    assertThat(sent.getProviderMessageId()).startsWith("M-");
    assertThat(sent.getSentAt()).isEqualTo(at(12, 9, 10, 0));
    SmsLog failed = log(fail, SmsType.APPROVED);
    assertThat(failed.getStatus()).isEqualTo(SmsStatus.FAILED);
    assertThat(failed.getErrorMessage()).isEqualTo("잘못된 번호");
  }

  @Test
  void 한_시간이_지난_문자와_그사이_반납된_대여의_연체_안내는_보내지_않는다() {
    clock.set(at(12, 9, 10, 0));
    Loan stale = loan(at(12, 9, 10, 0), at(12, 10, 17, 0));
    smsService.queue(stale, SmsType.APPROVED);
    clock.set(at(12, 10, 17, 1));
    Loan returned = loan(at(12, 9, 10, 0), at(12, 10, 17, 0));
    smsService.queue(returned, SmsType.OVERDUE);
    returned.markReturned(at(12, 10, 17, 5), true, true);
    clock.set(at(12, 10, 17, 10));

    dispatcher.dispatchPending();

    assertThat(log(stale, SmsType.APPROVED).getErrorMessage()).isEqualTo("발송 시간이 지나 보내지 않음");
    assertThat(log(returned, SmsType.OVERDUE).getErrorMessage()).isEqualTo("이미 반납되어 보내지 않음");
    assertThat(sender.sent).isEmpty();
  }

  @Test
  void 보내는_도중_꺼져_SENDING으로_남은_문자는_다시_보내지_않고_실패로_정리한다() {
    clock.set(at(12, 9, 10, 0));
    Loan loan = loan(at(12, 9, 10, 0), at(12, 10, 17, 0));
    smsService.queue(loan, SmsType.APPROVED);
    log(loan, SmsType.APPROVED).markSending();

    dispatcher.dispatchPending();
    assertThat(sender.sent).isEmpty();

    dispatcher.closeInterrupted();

    SmsLog closed = log(loan, SmsType.APPROVED);
    assertThat(closed.getStatus()).isEqualTo(SmsStatus.FAILED);
    assertThat(closed.getErrorMessage()).isEqualTo("발송 결과를 확인하지 못해 다시 보내지 않음");
  }

  @Test
  void 발송_설정이_없으면_대기로_둔다() {
    clock.set(at(12, 9, 10, 0));
    Loan loan = loan(at(12, 9, 10, 0), at(12, 10, 17, 0));
    smsService.queue(loan, SmsType.APPROVED);
    sender.enabled = false;

    dispatcher.dispatchPending();

    assertThat(log(loan, SmsType.APPROVED).getStatus()).isEqualTo(SmsStatus.PENDING);
  }

  // ---------------------------------------------------------------- helpers

  private void runReminderAt(LocalDateTime now) {
    clock.set(now);
    reminderJob.queueDueMessages();
  }

  private List<SmsType> types(Loan loan) {
    return smsRepository.findAll().stream()
        .filter(s -> s.getLoan().getId().equals(loan.getId()))
        .map(SmsLog::getType)
        .toList();
  }

  private SmsLog log(Loan loan, SmsType type) {
    return smsRepository.findAll().stream()
        .filter(s -> s.getLoan().getId().equals(loan.getId()) && s.getType() == type)
        .findFirst()
        .orElseThrow();
  }

  private Loan loan(LocalDateTime issuedAt, LocalDateTime dueAt) {
    seq++;
    Borrower borrower = borrowerRepository.save(new Borrower("2023%04d".formatted(seq)));
    RentalRequest request =
        requestRepository.save(
            new RentalRequest(
                UUID.randomUUID().toString(),
                borrower,
                umbrella,
                "학생" + seq,
                "0101234%04d".formatted(seq),
                "컴퓨터공학부",
                "웹응용소프트웨어공학과",
                issuedAt));
    request.approve();
    Unit unit = unitRepository.save(new Unit(umbrella, "S-" + seq));
    return loanRepository.save(
        new Loan(request, staff, Set.of(unit), issuedAt, dueAt, true, true, null, ""));
  }

  private static LocalDateTime at(int month, int day, int hour, int minute) {
    return LocalDateTime.of(2026, month, day, hour, minute);
  }

  /** 보낸 문자를 기록하는 가짜 발송기. failFor에 넣은 "번호|대여ID"의 번호는 실패시킵니다. */
  static class FakeSmsSender implements SmsSender {
    boolean enabled;
    final List<String> sent = new ArrayList<>();
    final List<String> failingPhones = new ArrayList<>();

    void reset() {
      enabled = true;
      sent.clear();
      failingPhones.clear();
    }

    void failFor(String phoneAndLoan) {
      failingPhones.add(phoneAndLoan.split("\\|")[0]);
    }

    @Override
    public boolean enabled() {
      return enabled;
    }

    @Override
    public String send(String to, String text) {
      if (failingPhones.contains(to)) {
        throw new SmsSendException("잘못된 번호");
      }
      sent.add(to);
      return "M-" + sent.size();
    }
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class FakeSms {
    @Bean
    @Primary
    FakeSmsSender fakeSmsSender() {
      return new FakeSmsSender();
    }
  }
}
