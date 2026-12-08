package kr.ac.dongyang.loan.borrower.dto;

import kr.ac.dongyang.loan.borrower.Borrower;

/** 학생 목록 항목. name은 가장 최근 신청서의 이름입니다. */
public record BorrowerResponse(String studentNo, String name, int lateCount, boolean suspended) {

  public static BorrowerResponse of(Borrower borrower, String name) {
    return new BorrowerResponse(
        borrower.getStudentNo(), name, borrower.getLateCount(), borrower.isSuspended());
  }
}
