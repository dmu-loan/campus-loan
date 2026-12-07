package kr.ac.dongyang.loan.notification;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.stream.Collectors;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.rental.Loan;

/** 학생에게 보내는 문자 내용 */
final class SmsMessages {

  private static final String PREFIX = "[빌려드립니다] ";
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

  private SmsMessages() {}

  static String of(SmsType type, Loan loan) {
    String item = loan.getRequest().getItem().getName();
    String due = formatDue(loan.getDueAt());
    return PREFIX
        + switch (type) {
          case APPROVED ->
              item
                  + " 대여가 승인되었습니다. 고유번호 "
                  + unitCodes(loan)
                  + ", 반납 기한은 "
                  + due
                  + "까지입니다. 총학생회실로 반납해 주세요.";
          case DUE_REMINDER -> item + " 반납 기한은 " + due + "까지입니다. 늦지 않게 총학생회실로 반납해 주세요.";
          case RETURNED -> item + " 반납이 완료되었습니다. 이용해 주셔서 감사합니다.";
          case OVERDUE ->
              item + " 반납 기한(" + due + ")이 지났습니다. 빨리 총학생회실로 반납해 주세요. 연체가 3회 쌓이면 이용이 제한됩니다.";
        };
  }

  /** 예: 12월 10일(목) 17:00 */
  static String formatDue(LocalDateTime dueAt) {
    String weekday = dueAt.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN);
    return dueAt.getMonthValue()
        + "월 "
        + dueAt.getDayOfMonth()
        + "일("
        + weekday
        + ") "
        + dueAt.format(TIME);
  }

  private static String unitCodes(Loan loan) {
    return loan.getUnits().stream().map(Unit::getCode).sorted().collect(Collectors.joining(", "));
  }
}
