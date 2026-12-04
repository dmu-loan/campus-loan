package kr.ac.dongyang.loan.item;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnitRepository extends JpaRepository<Unit, Long> {

  List<Unit> findByItemIdOrderByIdAsc(Long itemId);

  boolean existsByCode(String code);
}
