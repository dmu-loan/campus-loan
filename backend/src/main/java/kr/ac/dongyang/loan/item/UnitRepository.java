package kr.ac.dongyang.loan.item;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UnitRepository extends JpaRepository<Unit, Long> {

  List<Unit> findByItemIdOrderByIdAsc(Long itemId);

  boolean existsByCode(String code);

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
