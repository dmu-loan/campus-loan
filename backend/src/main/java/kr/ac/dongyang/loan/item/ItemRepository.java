package kr.ac.dongyang.loan.item;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ItemRepository extends JpaRepository<Item, Long> {

  /** 삭제(숨김)하지 않은 품목을 화면 정렬 순서대로 */
  List<Item> findByRetiredAtIsNullOrderByDisplayOrderAscIdAsc();

  /** 숨기지 않은 품목 중 가장 큰 표시 순서 (없으면 0). 새 품목은 이 뒤에 붙입니다. */
  @Query("select coalesce(max(i.displayOrder), 0) from Item i where i.retiredAt is null")
  int findMaxDisplayOrder();

  /** 학생 신청: 공유 잠금. 여러 신청은 함께 진행되고, 숨김 처리와는 서로 기다립니다. */
  @Lock(LockModeType.PESSIMISTIC_READ)
  @Query("select i from Item i where i.id = :id")
  Optional<Item> findForShare(Long id);

  /** 숨김 처리: 배타 잠금. 진행 중인 신청이 끝난 뒤에 대기 신청을 확인합니다. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select i from Item i where i.id = :id")
  Optional<Item> findForUpdate(Long id);
}
