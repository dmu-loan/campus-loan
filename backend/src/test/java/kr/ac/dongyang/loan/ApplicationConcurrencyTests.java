package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.rental.ApplicationController;
import kr.ac.dongyang.loan.rental.dto.ApplicationRequest;
import kr.ac.dongyang.loan.rental.dto.ApplicationResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 같은 학번·같은 신청서가 동시에 들어올 때 한 건만 접수되는지 확인합니다.
 *
 * <p>여러 스레드가 각자 트랜잭션을 커밋해야 하므로 테스트 트랜잭션을 쓰지 않고, 끝나면 직접 지웁니다.
 */
@Import({TestcontainersConfiguration.class, MutableClock.Config.class})
@SpringBootTest
class ApplicationConcurrencyTests {

  private static final int THREADS = 4;
  private static final String STUDENT_NO = "20239999";
  private static final String STAFF_NAME = "동시성 임원";

  @Autowired ApplicationController controller;
  @Autowired MutableClock clock;
  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired JdbcTemplate jdbc;
  @Autowired TransactionTemplate tx;

  Item item;

  @BeforeEach
  void setUp() {
    clock.set(LocalDateTime.of(2026, 12, 9, 14, 30)); // 수요일 운영시간
    item = itemRepository.save(new Item("동시성 우산", ReturnPolicy.NEXT_DAY, null, 99));
    unitRepository.save(new Unit(item, item.getId() + "-1"));
  }

  @AfterEach
  void cleanUp() {
    jdbc.update(
        "delete from loan where request_id in (select id from rental_request where student_no = ?)",
        STUDENT_NO);
    jdbc.update("delete from staff where name = ?", STAFF_NAME);
    jdbc.update("delete from rental_request where student_no = ?", STUDENT_NO);
    jdbc.update("delete from borrower where student_no = ?", STUDENT_NO);
    jdbc.update("delete from unit where item_id = ?", item.getId());
    jdbc.update("delete from item where id = ?", item.getId());
  }

  @Test
  void 같은_신청서를_동시에_보내면_한_건만_접수되고_모두_같은_결과를_받는다() throws Exception {
    String token = UUID.randomUUID().toString();

    List<Object> results = runTogether(() -> controller.apply(request(token)));

    assertThat(results).allMatch(ApplicationResponse.class::isInstance);
    assertThat(results.stream().map(r -> ((ApplicationResponse) r).id()).distinct()).hasSize(1);
    assertThat(countRequests()).isEqualTo(1);
  }

  @Test
  void 처음_신청하는_학번이_서로_다른_신청서를_동시에_보내면_한_건만_접수된다() throws Exception {
    List<Object> results =
        runTogether(() -> controller.apply(request(UUID.randomUUID().toString())));

    assertThat(results).filteredOn(ApplicationResponse.class::isInstance).hasSize(1);
    assertThat(countRequests()).isEqualTo(1);
  }

  @Test
  void 이미_있는_학번이_서로_다른_신청서를_동시에_보내도_한_건만_접수된다() throws Exception {
    borrowerRepository.save(new Borrower(STUDENT_NO));

    List<Object> results =
        runTogether(() -> controller.apply(request(UUID.randomUUID().toString())));

    assertThat(results).filteredOn(ApplicationResponse.class::isInstance).hasSize(1);
    assertThat(countRequests()).isEqualTo(1);
  }

  @Test
  void 관리자가_승인하는_사이에_새로_신청하면_미반납_대여로_막힌다() throws Exception {
    ApplicationResponse first = controller.apply(request(UUID.randomUUID().toString()));
    jdbc.update("insert into staff (name) values (?)", STAFF_NAME);
    Long staffId =
        jdbc.queryForObject("select id from staff where name = ?", Long.class, STAFF_NAME);

    // 관리자 승인처럼 학번 행을 잠그고 대여를 만든 뒤, 잠시 커밋하지 않고 기다립니다.
    CountDownLatch approving = new CountDownLatch(1);
    ExecutorService pool = Executors.newSingleThreadExecutor();
    try {
      Future<?> approval =
          pool.submit(
              () ->
                  tx.executeWithoutResult(
                      status -> {
                        jdbc.queryForList(
                            "select * from borrower where student_no = ? for update", STUDENT_NO);
                        jdbc.update(
                            "insert into loan (request_id, staff_id, issued_at, due_at,"
                                + " deposit_received, student_card_received)"
                                + " values (?, ?, now(), now(), true, true)",
                            first.id(),
                            staffId);
                        jdbc.update(
                            "update rental_request set status = 'APPROVED' where id = ?",
                            first.id());
                        approving.countDown();
                        try {
                          Thread.sleep(1000);
                        } catch (InterruptedException e) {
                          Thread.currentThread().interrupt();
                        }
                      }));
      assertThat(approving.await(5, TimeUnit.SECONDS)).isTrue();

      // 승인이 커밋되기 전에 시작해 학번 잠금을 기다렸다가, 승인으로 생긴 대여를 보고 막혀야 합니다.
      assertThatThrownBy(() -> controller.apply(request(UUID.randomUUID().toString())))
          .isInstanceOf(ApiException.class)
          .hasMessage("반납하지 않은 물품이 있어 신청할 수 없습니다.");
      approval.get(10, TimeUnit.SECONDS);
    } finally {
      pool.shutdownNow();
    }
    assertThat(countRequests()).isEqualTo(1);
  }

  /** 모든 스레드가 준비된 뒤 한꺼번에 출발시키고, 결과나 예외를 모읍니다. */
  private List<Object> runTogether(Callable<Object> task) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(THREADS);
    CountDownLatch ready = new CountDownLatch(THREADS);
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<Object>> futures = new ArrayList<>();
      for (int i = 0; i < THREADS; i++) {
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
      ready.await(5, TimeUnit.SECONDS);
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

  private long countRequests() {
    return jdbc.queryForObject(
        "select count(*) from rental_request where student_no = ?", Long.class, STUDENT_NO);
  }

  private ApplicationRequest request(String token) {
    return new ApplicationRequest(
        token, "컴퓨터공학부", "웹응용소프트웨어공학과", STUDENT_NO, "홍길동", "01012345678", item.getId(), true);
  }
}
