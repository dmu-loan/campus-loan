package kr.ac.dongyang.loan.borrower;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BorrowerRepository extends JpaRepository<Borrower, String> {

  /** 승인·반납·제한 변경할 때 학번 행을 잠가 연체 횟수와 제한 판정이 겹치지 않게 합니다. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select b from Borrower b where b.studentNo = :studentNo")
  Optional<Borrower> findForUpdate(String studentNo);
}
