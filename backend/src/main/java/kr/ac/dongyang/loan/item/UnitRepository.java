package kr.ac.dongyang.loan.item;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UnitRepository extends JpaRepository<Unit, Long> {

  List<Unit> findByItemIdOrderByIdAsc(Long itemId);

  boolean existsByCode(String code);

  List<Unit> findByItemIdAndStatusOrderByIdAsc(Long itemId, UnitStatus status);

  /** 승인할 때 고른 고유번호 행을 잠가, 다른 관리자가 같은 번호를 동시에 배정하지 못하게 합니다. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from Unit u where u.id in :ids order by u.id")
  List<Unit> findAllForUpdate(Collection<Long> ids);

  /** 품목·상태별 고유번호 수 (전체·대여 중·대여 가능 수량 계산용) */
  @Query(
      "select u.item.id as itemId, u.status as status, count(u) as count"
          + " from Unit u group by u.item.id, u.status")
  List<StatusCount> countByItemAndStatus();

  long countByItemIdAndStatus(Long itemId, UnitStatus status);

  interface StatusCount {
    Long getItemId();

    UnitStatus getStatus();

    long getCount();
  }
}
