package kr.ac.dongyang.loan.staff;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AdminAccountRepository extends JpaRepository<AdminAccount, Long> {

  Optional<AdminAccount> findByUsername(String username);

  boolean existsByUsername(String username);

  Optional<AdminAccount> findByStaffId(Long staffId);

  /** 임원과 연결되지 않은 계정. 서버 시작 시 만드는 최고 관리자 계정만 이렇게 만들어집니다. */
  List<AdminAccount> findByStaffIsNull();

  List<AdminAccount> findByStaffIdIn(Collection<Long> staffIds);

  /**
   * 로그인할 수 있는 마스터 계정을 잠가서 가져옵니다 (임원과 연결되지 않은 최고 관리자 포함, 비활성 임원 제외).
   *
   * <p>두 마스터가 동시에 서로를 강등·비활성화해도, 뒤 요청은 앞 요청이 끝난 뒤의 최신 목록으로 "마지막 마스터"를 판단합니다.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select a from AdminAccount a left join a.staff s"
          + " where a.role = kr.ac.dongyang.loan.staff.Role.MASTER"
          + " and a.username not like '~retired-%' and (s is null or s.active = true)")
  List<AdminAccount> lockActiveMasters();
}
