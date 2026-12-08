package kr.ac.dongyang.loan.stats;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.rental.RequestStatus;
import kr.ac.dongyang.loan.stats.dto.DashboardResponse;
import kr.ac.dongyang.loan.stats.dto.DashboardResponse.DailyCount;
import kr.ac.dongyang.loan.stats.dto.DashboardResponse.ItemCount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

  private static final int WEEK_DAYS = 7;

  private final Clock clock;
  private final RentalRequestRepository requests;
  private final LoanRepository loans;

  public DashboardService(Clock clock, RentalRequestRepository requests, LoanRepository loans) {
    this.clock = clock;
    this.requests = requests;
    this.loans = loans;
  }

  @Transactional(readOnly = true)
  public DashboardResponse dashboard() {
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    LocalDate today = now.toLocalDate();

    List<Loan> unreturned = loans.findUnreturned();
    long overdue = unreturned.stream().filter(loan -> loan.isOverdue(now)).count();

    LocalDate weekStart = today.minusDays(WEEK_DAYS - 1);
    List<Loan> week =
        loans.findIssuedBetween(weekStart.atStartOfDay(), today.plusDays(1).atStartOfDay());
    Map<LocalDate, Long> daily = new LinkedHashMap<>();
    for (int i = 0; i < WEEK_DAYS; i++) {
      daily.put(weekStart.plusDays(i), 0L);
    }
    Map<Long, ItemCount> byItem = new LinkedHashMap<>();
    for (Loan loan : week) {
      daily.merge(loan.getIssuedAt().toLocalDate(), 1L, Long::sum);
      Item item = loan.getRequest().getItem();
      byItem.merge(
          item.getId(),
          new ItemCount(item.getId(), item.getName(), 1),
          (a, b) -> new ItemCount(a.itemId(), a.title(), a.count() + 1));
    }
    List<ItemCount> items = new ArrayList<>(byItem.values());
    items.sort(Comparator.comparingLong(ItemCount::count).reversed());

    return new DashboardResponse(
        now,
        requests.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            today.atStartOfDay(), today.plusDays(1).atStartOfDay()),
        requests.countByStatus(RequestStatus.PENDING),
        unreturned.size() - overdue,
        overdue,
        loans.countAwaitingSettlement(),
        new DashboardResponse.Week(
            daily.entrySet().stream().map(e -> new DailyCount(e.getKey(), e.getValue())).toList(),
            items));
  }
}
