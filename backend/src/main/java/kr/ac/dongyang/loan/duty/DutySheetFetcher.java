package kr.ac.dongyang.loan.duty;

/** 공개 Google Sheets의 탭 하나를 CSV로 받아 옵니다. 테스트에서는 가짜로 바꿉니다. */
public interface DutySheetFetcher {

  /**
   * @param tab 탭 이름 (예: 11월). 탭이 없으면 Google은 첫 번째 탭을 줍니다.
   * @throws SheetUnavailableException 비공개·없는 문서이거나 응답이 CSV가 아닐 때
   */
  String fetchCsv(String sheetId, String tab);

  class SheetUnavailableException extends RuntimeException {
    public SheetUnavailableException(String message) {
      super(message);
    }
  }
}
