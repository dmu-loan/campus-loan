package kr.ac.dongyang.loan.item;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ItemRepository extends JpaRepository<Item, Long> {

  /** 삭제(숨김)하지 않은 품목을 화면 정렬 순서대로 */
  List<Item> findByRetiredAtIsNullOrderByDisplayOrderAscIdAsc();

  /** 숨기지 않은 품목 중 가장 큰 표시 순서 (없으면 0). 새 품목은 이 뒤에 붙입니다. */
  @Query("select coalesce(max(i.displayOrder), 0) from Item i where i.retiredAt is null")
  int findMaxDisplayOrder();
}
