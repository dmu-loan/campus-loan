package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.rental.AdminApplicationController;
import kr.ac.dongyang.loan.rental.ApplicationController;
import kr.ac.dongyang.loan.rental.ApplicationService;
import kr.ac.dongyang.loan.rental.dto.ApplicationRequest;
import kr.ac.dongyang.loan.rental.dto.ApproveRequest;
import kr.ac.dongyang.loan.rental.dto.LoanResponse;
import kr.ac.dongyang.loan.staff.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 여러 관리자가 동시에 승인할 때 한 건만 승인되고, 실패한 승인은 아무것도 남기지 않는지 확인합니다.
 *
 * <p>여러 스레드가 각자 트랜잭션을 커밋해야 하므로 테스트 트랜잭션을 쓰지 않고, 끝나면 직접 지웁니다.
 */
@Import({TestcontainersConfiguration.class, MutableClock.Config.class})
@SpringBootTest
class ApprovalConcurrencyTests {

  private static final int THREADS = 4;
  private static final String STUDENT_PREFIX = "2023880";
  private static final String STAFF_NAME = "동시 승인 임원";
  private static final String ACTOR = "동시 승인 관리자";
  private static final AdminPrincipal ADMIN = new AdminPrincipal(-1L, ACTOR, Role.ADMIN, "test");

  @Autowired ApplicationController applications;
  @Autowired ApplicationService applicationService;
  @Autowired AdminApplicationController approvals;
  @Autowired MutableClock clock;
  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired JdbcTemplate jdbc;

  Item item;
  Long staffId;

  @BeforeEach
  void setUp() {
    clock.set(LocalDateTime.of(2026, 12, 9, 14, 30)); // 수요일 운영시간
    item = itemRepository.save(new Item("동시 승인 축구공", ReturnPolicy.NEXT_DAY, null, 99));
    jdbc.update("insert into staff (name) values (?)", STAFF_NAME);
    staffId = jdbc.queryForObject("select id from staff where name = ?", Long.class, STAFF_NAME);
  }

  @AfterEach
  void cleanUp() {
    String students =
        "select id from rental_request where student_no like '" + STUDENT_PREFIX + "%'";
    String loans = "select id from loan where request_id in (" + students + ")";
    jdbc.update("delete from sms_log where loan_id in (" + loans + ")");
    jdbc.update("delete from loan_unit where loan_id in (" + loans + ")");
    jdbc.update("delete from loan where request_id in (" + students + ")");
    jdbc.update("delete from audit_log where actor = ?", ACTOR);
    jdbc.update("delete from rental_request where student_no like ?", STUDENT_PREFIX + "%");
    jdbc.update("delete from borrower where student_no like ?", STUDENT_PREFIX + "%");
    jdbc.update("delete from staff where name = ?", STAFF_NAME);
    jdbc.update("delete from unit where item_id = ?", item.getId());
    jdbc.update("delete from item where id = ?", item.getId());
  }

  @Test
  void 같은_신청을_여러_관리자가_동시에_승인하면_한_건만_승인된다() throws Exception {
    List<Long> unitIds = new ArrayList<>();
    for (int i = 1; i <= THREADS; i++) {
      unitIds.add(unitRepository.save(new Unit(item, item.getId() + "-" + i)).getId());
    }
    Long requestId = apply(STUDENT_PREFIX + "0");

    // 관리자마다 서로 다른 고유번호를 골라 같은 신청을 승인합니다.
    List<Callable<Object>> tasks = new ArrayList<>();
    for (Long unitId : unitIds) {
      tasks.add(() -> approvals.approve(requestId, approve(unitId), ADMIN));
    }
    List<Object> results = runTogether(tasks);

    assertOneWinnerOthersConflict(results);
    assertThat(count("select count(*) from loan where request_id = ?", requestId)).isEqualTo(1);
    assertThat(rentedUnits()).isEqualTo(1);
    assertAllocationsAndSideEffects(1);
  }

  @Test
  void 서로_다른_신청에_같은_고유번호를_동시에_배정하면_한_건만_성공하고_나머지는_되돌려진다() throws Exception {
    Long unitId = unitRepository.save(new Unit(item, item.getId() + "-1")).getId();
    List<Long> requestIds = new ArrayList<>();
    for (int i = 0; i < THREADS; i++) {
      requestIds.add(apply(STUDENT_PREFIX + i));
    }

    List<Callable<Object>> tasks = new ArrayList<>();
    for (Long requestId : requestIds) {
      tasks.add(() -> approvals.approve(requestId, approve(unitId), ADMIN));
    }
    List<Object> results = runTogether(tasks);

    assertOneWinnerOthersConflict(results);
    assertThat(
            results.stream()
                .filter(ApiException.class::isInstance)
                .map(r -> ((ApiException) r).getMessage()))
        .allMatch(message -> message.startsWith("다른 관리자가 먼저 배정했거나"));
    assertThat(rentedUnits()).isEqualTo(1);
    // 실패한 승인은 통째로 되돌려져 신청이 대기 상태로 남습니다.
    assertThat(countRequests("APPROVED")).isEqualTo(1);
    assertThat(countRequests("PENDING")).isEqualTo(THREADS - 1);
    assertAllocationsAndSideEffects(1);
  }

  @Test
  void 학생이_다시_신청하는_순간_승인해도_교착_없이_처리된다() throws Exception {
    // 승인(신청 → 학번)과 신청(학번 → 신청)의 잠금 순서가 엇갈리면 교착이 생겨 한쪽 트랜잭션이 실패합니다.
    // 순서가 맞으면 승인은 늘 성공하고, 재신청은 누가 먼저 학번을 잠갔는지에 따라 대기 신청 또는 미반납으로 409를 받습니다.
    // 컨트롤러는 교착을 재시도로 감추므로 재신청은 서비스를 바로 부릅니다.
    int rounds = 8;
    for (int i = 0; i < rounds; i++) {
      String studentNo = STUDENT_PREFIX + i;
      Long unitId = unitRepository.save(new Unit(item, item.getId() + "-" + i)).getId();
      Long requestId = apply(studentNo);

      List<Object> results =
          runTogether(
              List.of(
                  () -> approvals.approve(requestId, approve(unitId), ADMIN),
                  () -> applicationService.apply(request(studentNo))));

      assertThat(results.get(0)).as("%d회차 승인", i).isInstanceOf(LoanResponse.class);
      assertThat(results.get(1))
          .as("%d회차 재신청", i)
          .isInstanceOfSatisfying(
              ApiException.class,
              e ->
                  assertThat(e.getMessage())
                      .isIn("승인 대기 중인 신청이 있어 새로 신청할 수 없습니다.", "반납하지 않은 물품이 있어 신청할 수 없습니다."));
    }
    assertAllocationsAndSideEffects(rounds);
  }

  private void assertOneWinnerOthersConflict(List<Object> results) {
    assertThat(results).filteredOn(LoanResponse.class::isInstance).hasSize(1);
    assertThat(results)
        .filteredOn(r -> !(r instanceof LoanResponse))
        .hasSize(THREADS - 1)
        .allMatch(
            r -> r instanceof ApiException e && e.getStatus() == HttpStatus.CONFLICT,
            "409 ApiException");
  }

  /** 대여·고유번호 배정·문자 대기·작업 이력이 성공한 승인 수만큼만 남았는지 확인합니다. */
  private void assertAllocationsAndSideEffects(long expected) {
    String loans =
        "select l.id from loan l join rental_request r on r.id = l.request_id"
            + " where r.student_no like '"
            + STUDENT_PREFIX
            + "%'";
    assertThat(count("select count(*) from (" + loans + ") x")).isEqualTo(expected);
    assertThat(count("select count(*) from loan_unit where loan_id in (" + loans + ")"))
        .isEqualTo(expected);
    assertThat(count("select count(*) from sms_log where loan_id in (" + loans + ")"))
        .isEqualTo(expected);
    assertThat(count("select count(*) from audit_log where actor = ?", ACTOR)).isEqualTo(expected);
  }

  /** 모든 스레드가 준비된 뒤 한꺼번에 출발시키고, 결과나 예외를 모읍니다. */
  private List<Object> runTogether(List<Callable<Object>> tasks) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
    CountDownLatch ready = new CountDownLatch(tasks.size());
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<Object>> futures = new ArrayList<>();
      for (Callable<Object> task : tasks) {
        futures.add(
            pool.submit(
                () -> {
                  ready.countDown();
                  start.await();
                  try {
                    return task.call();
                  } catch (Exception e) {
                    return e;
                  }
                }));
      }
      assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
      start.countDown();
      List<Object> results = new ArrayList<>();
      for (Future<Object> future : futures) {
        results.add(future.get(30, TimeUnit.SECONDS));
      }
      return results;
    } finally {
      pool.shutdownNow();
    }
  }

  private Long apply(String studentNo) {
    return applications.apply(request(studentNo)).id();
  }

  private ApplicationRequest request(String studentNo) {
    return new ApplicationRequest(
        UUID.randomUUID().toString(),
        "컴퓨터공학부",
        "웹응용소프트웨어공학과",
        studentNo,
        "홍길동",
        "01012345678",
        item.getId(),
        true);
  }

  private ApproveRequest approve(Long unitId) {
    return new ApproveRequest(List.of(unitId), staffId, true, true, null, null);
  }

  private long rentedUnits() {
    return count("select count(*) from unit where item_id = ? and status = 'RENTED'", item.getId());
  }

  private long countRequests(String status) {
    return count(
        "select count(*) from rental_request where student_no like ? and status = ?",
        STUDENT_PREFIX + "%",
        status);
  }

  private long count(String sql, Object... args) {
    return jdbc.queryForObject(sql, Long.class, args);
  }
}
