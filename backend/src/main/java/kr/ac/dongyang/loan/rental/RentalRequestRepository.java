package kr.ac.dongyang.loan.rental;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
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

  /** 승인·취소할 때 신청 행을 잠가 두 관리자가 동시에 처리하지 못하게 합니다. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from RentalRequest r where r.id = :id")
  Optional<RentalRequest> findForUpdate(Long id);

  /** 신청 행을 잠그기 전에 학번 행을 먼저 잠그려고, 신청을 잠그지 않고 학번만 읽습니다. */
  @Query("select r.borrower.studentNo from RentalRequest r where r.id = :id")
  Optional<String> findStudentNoById(Long id);

  /** 관리자 신청 목록: 상태별, 이름·학번 검색(q가 빈 문자열이면 전체), 신청 시각이 빠른 순 */
  @Query(
      "select r from RentalRequest r join fetch r.item"
          + " where r.status = :status"
          + " and (:q = '' or r.name like concat('%', :q, '%')"
          + " or r.borrower.studentNo like concat('%', :q, '%'))"
          + " order by r.createdAt asc, r.id asc")
  List<RentalRequest> search(RequestStatus status, String q);

  long countByStatus(RequestStatus status);

  long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);

  /** 학번별 가장 최근 신청서의 이름 [학번, 이름] */
  @Query(
      "select r.borrower.studentNo, r.name from RentalRequest r where r.id in"
          + " (select max(r2.id) from RentalRequest r2 group by r2.borrower.studentNo)")
  List<Object[]> findLatestNames();

  boolean existsByItemIdAndStatus(Long itemId, RequestStatus status);
}
