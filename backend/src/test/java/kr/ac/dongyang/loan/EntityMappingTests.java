package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.RestrictionAction;
import kr.ac.dongyang.loan.borrower.RestrictionHistory;
import kr.ac.dongyang.loan.global.audit.AuditLog;
import kr.ac.dongyang.loan.global.setting.AppSetting;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemImage;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitStatus;
import kr.ac.dongyang.loan.notification.SmsLog;
import kr.ac.dongyang.loan.notification.SmsStatus;
import kr.ac.dongyang.loan.notification.SmsType;
import kr.ac.dongyang.loan.policy.Closure;
import kr.ac.dongyang.loan.policy.Holiday;
import kr.ac.dongyang.loan.policy.OperatingPolicy;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RequestStatus;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** 엔티티가 V1__init.sql 테이블에 실제로 저장·조회되는지 확인합니다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class EntityMappingTests {

  @Autowired EntityManager em;

  @Test
  void 신청부터_문자_기록까지_저장하고_다시_읽는다() {
    Staff staff = persist(new Staff("담당 임원 A", "복지국장", "01012345678"));
    AdminAccount account = persist(new AdminAccount(staff, "staff1", "{bcrypt}hash", Role.ADMIN));
    Item item = persist(new Item("우산", ReturnPolicy.NEXT_DAY, "현장에서 상태 확인", 1));
    Unit unit = persist(new Unit(item, item.getId() + "-1"));
    persist(new ItemImage(item, "image/png", new byte[] {1, 2, 3}));
    Borrower borrower = persist(new Borrower("20231234"));
    RentalRequest request =
        persist(
            new RentalRequest(
                "6f1c2b0e-8a7d-4c1e-9b2f-1d3e5a7c9f00",
                borrower,
                item,
                "홍길동",
                "01012345678",
                "컴퓨터공학부",
                "웹응용소프트웨어공학과",
                LocalDateTime.of(2026, 11, 18, 14, 10)));
    Loan loan =
        persist(
            new Loan(
                request,
                staff,
                Set.of(unit),
                LocalDateTime.of(2026, 11, 18, 14, 30),
                LocalDateTime.of(2026, 11, 19, 17, 0),
                true,
                true,
                null,
                null));
    persist(new SmsLog(loan, SmsType.APPROVED, "01012345678", "승인되었습니다.", LocalDateTime.now()));
    persist(new RestrictionHistory(borrower, RestrictionAction.SUSPEND, "누적 연체 3회", null));
    persist(new RestrictionHistory(borrower, RestrictionAction.RELEASE, "면담 후 해제", account));
    persist(new Closure(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18), "기말고사"));
    persist(new Holiday(LocalDate.of(2026, 12, 25), "기독탄신일", LocalDateTime.now()));
    persist(new AppSetting(AppSetting.DUTY_SHEET_ID, "sheet-id"));
    persist(new AuditLog(AuditLog.SYSTEM, "APPROVE", "신청 승인"));
    em.flush();
    em.clear();

    Loan found = em.find(Loan.class, loan.getId());
    assertThat(found.getUnits()).extracting(Unit::getCode).containsExactly(item.getId() + "-1");
    assertThat(found.getUnits()).extracting(Unit::getStatus).containsExactly(UnitStatus.AVAILABLE);
    assertThat(found.getRequest().getStatus()).isEqualTo(RequestStatus.PENDING);
    assertThat(found.getRequest().getCreatedAt()).isNotNull();
    assertThat(found.getMemo()).isEmpty();
    assertThat(found.isLate()).isFalse();
    assertThat(em.find(Borrower.class, "20231234").getLateCount()).isZero();
    assertThat(em.find(ItemImage.class, item.getId()).getData()).containsExactly(1, 2, 3);
    assertThat(em.createQuery("select s from SmsLog s", SmsLog.class).getSingleResult().getStatus())
        .isEqualTo(SmsStatus.PENDING);
    assertThat(em.find(AdminAccount.class, account.getId()).getSessionKey()).hasSize(36);
  }

  @Test
  void 운영_정책_기본값을_읽는다() {
    OperatingPolicy policy = em.find(OperatingPolicy.class, OperatingPolicy.SINGLETON_ID);

    assertThat(policy.getOpenDays()).isEqualTo("12345");
    assertThat(policy.getApplyCutoff()).hasToString("16:30");
    assertThat(em.find(AppSetting.class, AppSetting.USE_HOLIDAYS).getValue()).isEqualTo("true");
  }

  @Test
  void 같은_대여에_같은_종류_문자는_한_번만_저장된다() {
    Staff staff = persist(new Staff("담당 임원 A", null, null));
    Item item = persist(new Item("농구공", ReturnPolicy.SAME_DAY, null, 2));
    Borrower borrower = persist(new Borrower("20230001"));
    RentalRequest request =
        persist(
            new RentalRequest(
                "token-1", borrower, item, "김철수", "01011112222", "공학부", "학과", LocalDateTime.now()));
    Loan loan =
        persist(
            new Loan(
                request,
                staff,
                Set.of(),
                LocalDateTime.now(),
                LocalDateTime.now(),
                true,
                true,
                null,
                ""));
    persist(new SmsLog(loan, SmsType.OVERDUE, "01011112222", "연체", LocalDateTime.now()));

    assertThatThrownBy(
            () -> {
              em.persist(
                  new SmsLog(loan, SmsType.OVERDUE, "01011112222", "연체", LocalDateTime.now()));
              em.flush();
            })
        .hasMessageContaining("uk_sms_log_loan_type");
  }

  private <T> T persist(T entity) {
    em.persist(entity);
    return entity;
  }
}
