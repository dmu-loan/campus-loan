package kr.ac.dongyang.loan.rental;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RentalRequestRepository extends JpaRepository<RentalRequest, Long> {

  /** 같은 신청서를 다시 보냈는지 확인 (중복 접수 방지) */
  Optional<RentalRequest> findByRequestToken(String requestToken);
}
