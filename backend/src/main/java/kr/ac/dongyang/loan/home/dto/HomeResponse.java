package kr.ac.dongyang.loan.home.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import kr.ac.dongyang.loan.policy.Closure;

/** GET /api/home 응답. 학생 홈·대여 신청·운영 시간 화면이 함께 씁니다. */
public record HomeResponse(
    LocalDateTime now,
    boolean open,
    String closedReason,
    PolicyResponse policy,
    List<HomeItemResponse> items,
    Map<String, List<String>> departments,
    List<ClosureResponse> closures) {

  public record PolicyResponse(
      List<Integer> weekdays, LocalTime opens, LocalTime closes, LocalTime applyCutoff) {}

  /**
   * @param dueAt 지금 승인되면 정해질 반납 기한. 운영하지 않을 때는 null
   * @param imageUrl 사진 주소. 사진이 없으면 null (프론트엔드가 기본 아이콘 표시)
   */
  public record HomeItemResponse(
      Long id,
      String title,
      String imageUrl,
      boolean nextDay,
      long total,
      long rented,
      long available,
      LocalDateTime dueAt,
      String pickupNote) {}

  public record ClosureResponse(Long id, LocalDate startsOn, LocalDate endsOn, String reason) {

    public static ClosureResponse from(Closure closure) {
      return new ClosureResponse(
          closure.getId(), closure.getStartDate(), closure.getEndDate(), closure.getReason());
    }
  }
}
