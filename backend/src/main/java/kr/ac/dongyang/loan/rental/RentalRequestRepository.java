package kr.ac.dongyang.loan.rental;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RentalRequestRepository extends JpaRepository<RentalRequest, Long> {

  /** 같은 신청서를 다시 보냈는지 확인 (중복 접수 방지) */
  Optional<RentalRequest> findByRequestToken(String requestToken);

  /** 승인 대기 중인 신청 (한 번에 한 건만 신청). 잠금 조회라 다른 트랜잭션이 막 커밋한 신청도 보입니다. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select r from RentalRequest r where r.borrower.studentNo = :studentNo and r.status = :status")
  List<RentalRequest> findForUpdateByStudentNoAndStatus(String studentNo, RequestStatus status);
}
