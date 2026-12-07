package kr.ac.dongyang.loan.borrower;

import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 지각 반납·지각 정정에 따라 누적 연체 횟수를 바꾸고, 3회가 되면 자동으로 이용 제한합니다. */
@Service
public class LatePenaltyService {

  static final String AUTO_SUSPEND_REASON = "누적 연체 " + Borrower.AUTO_SUSPEND_LATE_COUNT + "회 자동 제한";

  private final BorrowerRepository borrowers;
  private final RestrictionHistoryRepository histories;
  private final AuditService audit;

  public LatePenaltyService(
      BorrowerRepository borrowers, RestrictionHistoryRepository histories, AuditService audit) {
    this.borrowers = borrowers;
    this.histories = histories;
    this.audit = audit;
  }

  /** 연체 1회 추가. 자동 제한되면 이력(처리자 없음)과 작업 이력을 남깁니다. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void addLate(String studentNo) {
    Borrower borrower = lock(studentNo);
    if (borrower.addLate()) {
      histories.save(
          new RestrictionHistory(borrower, RestrictionAction.SUSPEND, AUTO_SUSPEND_REASON, null));
      audit.recordSystem(
          AuditAction.AUTO_SUSPEND,
          "학번 " + studentNo + " 자동 이용 제한 (누적 연체 " + borrower.getLateCount() + "회)");
    }
  }

  /** 연체 1회 취소 (지각 정정). 이용 제한 상태는 그대로 둡니다. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void removeLate(String studentNo) {
    lock(studentNo).removeLate();
  }

  private Borrower lock(String studentNo) {
    return borrowers
        .findForUpdate(studentNo)
        .orElseThrow(() -> new IllegalStateException("학번이 없습니다: " + studentNo));
  }
}
