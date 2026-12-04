package kr.ac.dongyang.loan.borrower;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RestrictionHistoryRepository extends JpaRepository<RestrictionHistory, Long> {

  /** 학생별 이력, 최근 것부터 */
  List<RestrictionHistory> findByBorrowerStudentNoOrderByIdDesc(String studentNo);
}
