package kr.ac.dongyang.loan.rental;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RentalRequestRepository extends JpaRepository<RentalRequest, Long> {

  /** 같은 신청서를 다시 보냈는지 확인 (중복 접수 방지) */
  Optional<RentalRequest> findByRequestToken(String requestToken);

  /** 승인 대기 중인 신청이 있는 학번인지 확인 (한 번에 한 건만 신청) */
  boolean existsByBorrowerStudentNoAndStatus(String studentNo, RequestStatus status);
}
