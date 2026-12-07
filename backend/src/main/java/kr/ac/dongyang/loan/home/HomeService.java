package kr.ac.dongyang.loan.home;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.ac.dongyang.loan.home.dto.HomeResponse;
import kr.ac.dongyang.loan.home.dto.HomeResponse.ClosureResponse;
import kr.ac.dongyang.loan.home.dto.HomeResponse.HomeItemResponse;
import kr.ac.dongyang.loan.home.dto.HomeResponse.PolicyResponse;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemImageRepository;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.item.UnitStatus;
import kr.ac.dongyang.loan.policy.OperatingCalendar;
import kr.ac.dongyang.loan.policy.OperatingCalendar.OpenStatus;
import kr.ac.dongyang.loan.policy.OperatingCalendarService;
import kr.ac.dongyang.loan.rental.Departments;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HomeService {

  private final Clock clock;
  private final OperatingCalendarService calendarService;
  private final ItemRepository items;
  private final UnitRepository units;
  private final ItemImageRepository images;

  public HomeService(
      Clock clock,
      OperatingCalendarService calendarService,
      ItemRepository items,
      UnitRepository units,
      ItemImageRepository images) {
    this.clock = clock;
    this.calendarService = calendarService;
    this.items = items;
    this.units = units;
    this.images = images;
  }

  @Transactional(readOnly = true)
  public HomeResponse home() {
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    OperatingCalendar calendar = calendarService.load(now.toLocalDate());
    OpenStatus status = calendar.status(now);
    Map<Long, Map<UnitStatus, Long>> counts = countUnits();
    Set<Long> withImage = images.findAllItemIds();

    List<HomeItemResponse> itemResponses =
        items.findByRetiredAtIsNullOrderByDisplayOrderAscIdAsc().stream()
            .map(
                item ->
                    toItem(
                        item,
                        counts.getOrDefault(item.getId(), Map.of()),
                        withImage.contains(item.getId()),
                        status.open()
                            ? calendar.dueAt(item.getReturnPolicy(), now).orElse(null)
                            : null))
            .toList();

    return new HomeResponse(
        now,
        status.open(),
        status.closedReason(),
        new PolicyResponse(
            calendar.weekdays(), calendar.opensAt(), calendar.closesAt(), calendar.applyCutoff()),
        itemResponses,
        Departments.ALL,
        calendar.closures().stream().map(ClosureResponse::from).toList());
  }

  private static HomeItemResponse toItem(
      Item item, Map<UnitStatus, Long> count, boolean hasImage, LocalDateTime dueAt) {
    long total = count.values().stream().mapToLong(Long::longValue).sum();
    return new HomeItemResponse(
        item.getId(),
        item.getName(),
        hasImage ? "/api/items/" + item.getId() + "/image" : null,
        item.getReturnPolicy() == ReturnPolicy.NEXT_DAY,
        total,
        count.getOrDefault(UnitStatus.RENTED, 0L),
        count.getOrDefault(UnitStatus.AVAILABLE, 0L),
        dueAt,
        item.getPickupNote());
  }

  /** 품목 ID → (상태 → 개수) */
  private Map<Long, Map<UnitStatus, Long>> countUnits() {
    Map<Long, Map<UnitStatus, Long>> result = new HashMap<>();
    for (UnitRepository.StatusCount row : units.countByItemAndStatus()) {
      result
          .computeIfAbsent(row.getItemId(), id -> new EnumMap<>(UnitStatus.class))
          .put(row.getStatus(), row.getCount());
    }
    return result;
  }
}
