package kr.ac.dongyang.loan.item;

import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ItemImageRepository extends JpaRepository<ItemImage, Long> {

  /** 사진이 있는 품목 ID (사진 데이터는 읽지 않음) */
  @Query("select i.itemId from ItemImage i")
  Set<Long> findAllItemIds();
}
