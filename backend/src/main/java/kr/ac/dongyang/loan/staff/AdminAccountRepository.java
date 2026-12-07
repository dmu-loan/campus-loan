package kr.ac.dongyang.loan.staff;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminAccountRepository extends JpaRepository<AdminAccount, Long> {

  Optional<AdminAccount> findByUsername(String username);

  boolean existsByUsername(String username);

  Optional<AdminAccount> findByStaffId(Long staffId);
}
