package kr.ac.dongyang.loan.item;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

  /** 삭제(숨김)하지 않은 품목을 화면 정렬 순서대로 */
  List<Item> findByRetiredAtIsNullOrderByDisplayOrderAscIdAsc();
}
