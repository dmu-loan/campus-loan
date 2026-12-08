package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.item.AdminItemService;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.staff.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 물품 관리와 학생 신청이 동시에 일어날 때를 확인합니다.
 *
 * <p>여러 스레드가 각자 트랜잭션을 커밋해야 하므로 테스트 트랜잭션을 쓰지 않고, 끝나면 직접 지웁니다.
 */
@Import({TestcontainersConfiguration.class, MutableClock.Config.class})
@SpringBootTest
class ItemConcurrencyTests {

  private static final String ACTOR = "동시성 테스트";
  private static final String STUDENT_NO = "20238888";
  private static final AdminPrincipal ADMIN = new AdminPrincipal(-1L, ACTOR, Role.ADMIN, "test");

  @Autowired AdminItemService itemService;
  @Autowired ItemRepository itemRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RentalRequestRepository requestRepository;
  @Autowired TransactionTemplate transaction;
  @Autowired JdbcTemplate jdbc;

  Item item;

  @BeforeEach
  void setUp() {
    item = itemRepository.save(new Item("동시성 물품", ReturnPolicy.NEXT_DAY, null, 99));
  }

  @AfterEach
  void cleanUp() {
    jdbc.update("delete from rental_request where student_no = ?", STUDENT_NO);
    jdbc.update("delete from borrower where student_no = ?", STUDENT_NO);
    jdbc.update("delete from unit where item_id = ?", item.getId());
    jdbc.update("delete from item where id = ?", item.getId());
    jdbc.update("delete from audit_log where actor = ?", ACTOR);
  }

  @Test
  void 같은_고유번호를_동시에_등록하면_한_건만_등록되고_나머지는_409로_막힌다() throws Exception {
    int threads = 4;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<Object>> futures = new ArrayList<>();
      for (int i = 0; i < threads; i++) {
        futures.add(
            pool.submit(
                () -> {
                  start.await();
                  try {
                    return itemService.addUnit(item.getId(), "동시-1", ADMIN);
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

      // 중복 확인을 통과한 요청도 DB 유일 제약에 걸리고, 공통 예외 처리에서 409가 됩니다.
      assertThat(results).filteredOn(r -> !(r instanceof Exception)).hasSize(1);
      assertThat(results)
          .filteredOn(Exception.class::isInstance)
          .allMatch(e -> e instanceof ApiException || e instanceof DataIntegrityViolationException);
      assertThat(
              jdbc.queryForObject("select count(*) from unit where code = ?", Long.class, "동시-1"))
          .isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void 신청이_진행되는_동안_숨김_처리는_기다렸다가_대기_신청을_보고_409() throws Exception {
    ExecutorService pool = Executors.newSingleThreadExecutor();
    CountDownLatch locked = new CountDownLatch(1);
    try {
      // 학생 신청 트랜잭션처럼 품목을 공유 잠금하고 신청을 넣은 뒤, 잠시 커밋하지 않고 있습니다.
      Future<?> applying =
          pool.submit(
              () ->
                  transaction.executeWithoutResult(
                      status -> {
                        Item shared = itemRepository.findForShare(item.getId()).orElseThrow();
                        Borrower borrower = borrowerRepository.save(new Borrower(STUDENT_NO));
                        requestRepository.save(
                            new RentalRequest(
                                UUID.randomUUID().toString(),
                                borrower,
                                shared,
                                "홍길동",
                                "01012345678",
                                "컴퓨터공학부",
                                "웹응용소프트웨어공학과",
                                LocalDateTime.of(2026, 12, 9, 14, 30)));
                        locked.countDown();
                        sleep(500);
                      }));
      assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

      Exception error = null;
      try {
        itemService.retire(item.getId(), ADMIN);
      } catch (Exception e) {
        error = e;
      }
      applying.get(10, TimeUnit.SECONDS);

      assertThat(error).isInstanceOf(ApiException.class);
      assertThat(itemRepository.findById(item.getId()).orElseThrow().isRetired()).isFalse();
    } finally {
      pool.shutdownNow();
    }
  }

  private static void sleep(long millis) {
    try {
      Thread.sleep(millis);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
