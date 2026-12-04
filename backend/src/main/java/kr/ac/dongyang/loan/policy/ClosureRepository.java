package kr.ac.dongyang.loan.policy;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClosureRepository extends JpaRepository<Closure, Long> {

  /** 기준일 이후에 끝나는 기간 (지난 기간 제외) */
  List<Closure> findByEndDateGreaterThanEqualOrderByStartDateAsc(LocalDate date);

  List<Closure> findAllByOrderByStartDateAsc();
}
