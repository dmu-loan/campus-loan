package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import kr.ac.dongyang.loan.staff.AdminStaffService;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import kr.ac.dongyang.loan.staff.dto.AccountRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 두 마스터가 동시에 서로의 권한을 낮춰도 마스터가 최소 한 명 남는지 확인합니다.
 *
 * <p>여러 스레드가 각자 트랜잭션을 커밋해야 하므로 테스트 트랜잭션을 쓰지 않고, 끝나면 직접 되돌립니다.
 */
@Import({TestcontainersConfiguration.class, MutableClock.Config.class})
@SpringBootTest
class StaffConcurrencyTests {

  private static final String BOOTSTRAP = "hanultari";

  @Autowired AdminStaffService staffService;
  @Autowired StaffRepository staffRepository;
  @Autowired AdminAccountRepository accountRepository;
  @Autowired JdbcTemplate jdbc;

  final List<Long> staffIds = new ArrayList<>();
  final List<AdminAccount> masters = new ArrayList<>();

  @BeforeEach
  void setUp() {
    // 최초 마스터 계정은 임원과 연결되지 않아 API로 바꿀 수 없으므로, 이 테스트 동안만 ADMIN으로 둡니다.
    jdbc.update("update admin_account set role = 'ADMIN' where username = ?", BOOTSTRAP);
    for (String name : List.of("마스터 A", "마스터 B")) {
      Staff staff = staffRepository.save(new Staff(name, null, "01011112222"));
      staffIds.add(staff.getId());
      masters.add(
          accountRepository.save(
              new AdminAccount(staff, "master" + staffIds.size() + "x", "{noop}x", Role.MASTER)));
    }
  }

  @AfterEach
  void cleanUp() {
    for (Long id : staffIds) {
      jdbc.update("delete from admin_account where staff_id = ?", id);
      jdbc.update("delete from staff where id = ?", id);
    }
    jdbc.update("delete from audit_log where actor in ('마스터 A', '마스터 B')");
    jdbc.update("update admin_account set role = 'MASTER' where username = ?", BOOTSTRAP);
  }

  @Test
  void 두_마스터가_동시에_서로를_강등하면_한_명만_성공하고_마스터가_남는다() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<Object>> futures = new ArrayList<>();
      for (int i = 0; i < 2; i++) {
        AdminAccount actor = masters.get(i);
        AdminAccount target = masters.get(1 - i);
        Long targetStaffId = staffIds.get(1 - i);
        futures.add(
            pool.submit(
                () -> {
                  start.await();
                  try {
                    return staffService.changeAccount(
                        targetStaffId,
                        new AccountRequest(target.getUsername(), null, Role.ADMIN),
                        new AdminPrincipal(
                            actor.getId(), actor.getUsername(), Role.MASTER, "test"));
                  } catch (Exception e) {
                    return e;
                  }
                }));
      }
      start.countDown();
      List<Object> results = new ArrayList<>();
      for (Future<Object> future : futures) {
        results.add(future.get(30, TimeUnit.SECONDS));
      }

      assertThat(results).filteredOn(ApiException.class::isInstance).hasSize(1);
      assertThat(
              jdbc.queryForObject(
                  "select count(*) from admin_account where role = 'MASTER'", Long.class))
          .isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
  }
}
