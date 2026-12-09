package kr.ac.dongyang.loan.rental;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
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

  /** 반납·반환·지각 정정할 때 대여 행을 잠급니다. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select l from Loan l where l.id = :id")
  Optional<Loan> findForUpdate(Long id);

  /** 대여 행을 잠그기 전에 학번 행을 먼저 잠그려고, 대여를 잠그지 않고 학번만 읽습니다. */
  @Query("select l.request.borrower.studentNo from Loan l where l.id = :id")
  Optional<String> findStudentNoById(Long id);

  /** 승인 시각이 [from, to) 안인 대여, 최근 승인 순 (신청·품목·담당 임원을 함께 읽음) */
  @Query(
      "select l from Loan l join fetch l.request r join fetch r.item join fetch l.staff"
          + " where l.issuedAt >= :from and l.issuedAt < :to"
          + " order by l.issuedAt desc, l.id desc")
  List<Loan> findIssuedBetween(LocalDateTime from, LocalDateTime to);

  /** 학생 이력: 학번의 모든 대여, 최근 승인 순 */
  @Query(
      "select l from Loan l join fetch l.request r join fetch r.item"
          + " where r.borrower.studentNo = :studentNo"
          + " order by l.issuedAt desc, l.id desc")
  List<Loan> findByStudentNo(String studentNo);

  /** 반납했지만 받은 보증금·학생증을 아직 다 돌려주지 않은 대여 수 */
  @Query(
      "select count(l) from Loan l where l.returnedAt is not null"
          + " and ((l.depositReceived = true and l.depositReturned = false)"
          + " or (l.studentCardReceived = true and l.studentCardReturned = false))")
  long countAwaitingSettlement();

  /** 아직 반납하지 않은 대여 (문자 예약 발송·대시보드용) */
  @Query("select l from Loan l join fetch l.request r join fetch r.item where l.returnedAt is null")
  List<Loan> findUnreturned();
}
