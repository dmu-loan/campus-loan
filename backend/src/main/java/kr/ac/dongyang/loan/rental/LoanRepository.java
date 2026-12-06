package kr.ac.dongyang.loan.rental;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanRepository extends JpaRepository<Loan, Long> {

  /** 아직 반납하지 않은 대여가 있는 학번인지 */
  boolean existsByRequestBorrowerStudentNoAndReturnedAtIsNull(String studentNo);
}
