package kr.ac.dongyang.loan.rental;

import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

  /** 아직 반납하지 않은 대여가 있는 학번인지 */
  boolean existsByRequestBorrowerStudentNoAndReturnedAtIsNull(String studentNo);

  /**
   * 학번의 미반납 대여를 잠금 조회로 읽습니다.
   *
   * <p>잠금을 기다린 사이 커밋된 대여(관리자 승인)까지 보려면 스냅샷이 아닌 최신 값을 읽어야 합니다.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select l from Loan l where l.request.borrower.studentNo = :studentNo and l.returnedAt is null")
  List<Loan> findUnreturnedForUpdate(String studentNo);
}
