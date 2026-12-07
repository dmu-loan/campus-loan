package kr.ac.dongyang.loan.rental.dto;

import java.time.LocalDateTime;
import kr.ac.dongyang.loan.rental.RequestStatus;

/**
 * POST /api/applications 응답.
 *
 * @param dueAt 지금 승인되면 정해질 반납 기한 (실제 기한은 승인할 때 확정)
 */
public record ApplicationResponse(
    Long id, RequestStatus status, String itemTitle, LocalDateTime dueAt) {}
