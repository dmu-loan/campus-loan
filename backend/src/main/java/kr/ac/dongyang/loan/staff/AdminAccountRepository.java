package kr.ac.dongyang.loan.staff;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AdminAccountRepository extends JpaRepository<AdminAccount, Long> {

  Optional<AdminAccount> findByUsername(String username);

  boolean existsByUsername(String username);

  Optional<AdminAccount> findByStaffId(Long staffId);

  List<AdminAccount> findByStaffIdIn(Collection<Long> staffIds);

  /** 로그인할 수 있는 마스터 수 (임원과 연결되지 않은 최고 관리자 포함, 비활성 임원 제외) */
  @Query(
      "select count(a) from AdminAccount a left join a.staff s"
          + " where a.role = kr.ac.dongyang.loan.staff.Role.MASTER"
          + " and a.username not like '~retired-%' and (s is null or s.active = true)")
  long countActiveMasters();
}
