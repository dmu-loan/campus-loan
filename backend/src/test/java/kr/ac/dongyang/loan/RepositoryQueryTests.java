package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.borrower.RestrictionAction;
import kr.ac.dongyang.loan.borrower.RestrictionHistory;
import kr.ac.dongyang.loan.borrower.RestrictionHistoryRepository;
import kr.ac.dongyang.loan.global.audit.AuditLog;
import kr.ac.dongyang.loan.global.audit.AuditLogRepository;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.notification.SmsLog;
import kr.ac.dongyang.loan.notification.SmsLogRepository;
import kr.ac.dongyang.loan.notification.SmsType;
import kr.ac.dongyang.loan.policy.Closure;
import kr.ac.dongyang.loan.policy.ClosureRepository;
import kr.ac.dongyang.loan.policy.Holiday;
import kr.ac.dongyang.loan.policy.HolidayRepository;
import kr.ac.dongyang.loan.policy.OperatingPolicy;
import kr.ac.dongyang.loan.policy.OperatingPolicyRepository;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.annotation.Transactional;

/** Repository에 직접 선언한 조회 메서드가 의도대로 동작하는지 확인합니다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class RepositoryQueryTests {

  @Autowired StaffRepository staffRepository;
  @Autowired AdminAccountRepository adminAccountRepository;
  @Autowired AuditLogRepository auditLogRepository;
  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RestrictionHistoryRepository restrictionHistoryRepository;
  @Autowired RentalRequestRepository rentalRequestRepository;
  @Autowired LoanRepository loanRepository;
  @Autowired OperatingPolicyRepository operatingPolicyRepository;
  @Autowired ClosureRepository closureRepository;
  @Autowired HolidayRepository holidayRepository;
  @Autowired SmsLogRepository smsLogRepository;

  @Test
  void 관리자_계정을_아이디와_임원으로_찾는다() {
    Staff staff = staffRepository.save(new Staff("담당 임원 A", null, "01012345678"));
    adminAccountRepository.save(new AdminAccount(staff, "staff1", "hash", Role.ADMIN));

    assertThat(adminAccountRepository.findByUsername("staff1")).isPresent();
    assertThat(adminAccountRepository.existsByUsername("nobody")).isFalse();
    assertThat(adminAccountRepository.findByStaffId(staff.getId()))
        .get()
        .extracting(AdminAccount::getUsername)
        .isEqualTo("staff1");
    assertThat(staffRepository.findByActiveTrueOrderByIdAsc()).containsExactly(staff);
  }

  @Test
  void 숨기지_않은_품목을_정렬_순서대로_찾는다() {
    Item second = itemRepository.save(new Item("농구공", ReturnPolicy.SAME_DAY, null, 2));
    Item first = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    unitRepository.save(new Unit(first, first.getId() + "-1"));

    assertThat(itemRepository.findByRetiredAtIsNullOrderByDisplayOrderAscIdAsc())
        .containsExactly(first, second);
    assertThat(unitRepository.findByItemIdOrderByIdAsc(first.getId())).hasSize(1);
    assertThat(unitRepository.existsByCode(first.getId() + "-1")).isTrue();
  }

  @Test
  void 신청_토큰과_문자_발송_여부를_확인한다() {
    Staff staff = staffRepository.save(new Staff("담당 임원 A", null, null));
    Item item = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    Borrower borrower = borrowerRepository.save(new Borrower("20231234"));
    RentalRequest request =
        rentalRequestRepository.save(
            new RentalRequest(
                "token-1",
                borrower,
                item,
                "홍길동",
                "01012345678",
                "컴퓨터공학부",
                "웹응용소프트웨어공학과",
                LocalDateTime.now()));
    Loan loan =
        loanRepository.save(
            new Loan(
                request,
                staff,
                Set.of(),
                LocalDateTime.now(),
                LocalDateTime.now().plusHours(3),
                true,
                true,
                null,
                ""));
    smsLogRepository.save(
        new SmsLog(loan, SmsType.APPROVED, "01012345678", "승인", LocalDateTime.now()));

    assertThat(rentalRequestRepository.findByRequestToken("token-1")).contains(request);
    assertThat(smsLogRepository.existsByLoanIdAndType(loan.getId(), SmsType.APPROVED)).isTrue();
    assertThat(smsLogRepository.existsByLoanIdAndType(loan.getId(), SmsType.OVERDUE)).isFalse();
  }

  @Test
  void 학생별_제한_이력을_최근_것부터_찾는다() {
    Borrower borrower = borrowerRepository.save(new Borrower("20231234"));
    RestrictionHistory suspend =
        restrictionHistoryRepository.save(
            new RestrictionHistory(borrower, RestrictionAction.SUSPEND, "연체 3회", null));
    RestrictionHistory release =
        restrictionHistoryRepository.save(
            new RestrictionHistory(borrower, RestrictionAction.RELEASE, "해제", null));

    assertThat(restrictionHistoryRepository.findByBorrowerStudentNoOrderByIdDesc("20231234"))
        .containsExactly(release, suspend);
  }

  @Test
  void 휴무_공휴일_운영정책_작업이력을_찾는다() {
    LocalDate today = LocalDate.of(2026, 12, 4);
    closureRepository.save(
        new Closure(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 3), "지난 휴무"));
    Closure upcoming =
        closureRepository.save(
            new Closure(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18), "기말고사"));
    holidayRepository.save(new Holiday(LocalDate.of(2026, 12, 25), "기독탄신일", LocalDateTime.now()));
    holidayRepository.save(new Holiday(LocalDate.of(2027, 1, 1), "1월1일", LocalDateTime.now()));
    auditLogRepository.save(new AuditLog("staff1", "APPROVE", "첫 번째"));
    AuditLog latest = auditLogRepository.save(new AuditLog("staff1", "RETURN", "두 번째"));

    assertThat(closureRepository.findByEndDateGreaterThanEqualOrderByStartDateAsc(today))
        .containsExactly(upcoming);
    assertThat(closureRepository.findAllByOrderByStartDateAsc()).hasSize(2);
    assertThat(
            holidayRepository.findByDateBetweenOrderByDateAsc(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
        .extracting(Holiday::getName)
        .containsExactly("기독탄신일");
    assertThat(operatingPolicyRepository.findById(OperatingPolicy.SINGLETON_ID)).isPresent();
    assertThat(auditLogRepository.findByOrderByIdDesc(Limit.of(1))).containsExactly(latest);
  }
}
