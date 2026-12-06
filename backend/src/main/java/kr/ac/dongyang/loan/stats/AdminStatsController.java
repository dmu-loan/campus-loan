package kr.ac.dongyang.loan.stats;

import java.time.LocalDate;
import kr.ac.dongyang.loan.stats.dto.DashboardResponse;
import kr.ac.dongyang.loan.stats.dto.StatsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminStatsController {

  private final DashboardService dashboardService;
  private final StatsService statsService;

  public AdminStatsController(DashboardService dashboardService, StatsService statsService) {
    this.dashboardService = dashboardService;
    this.statsService = statsService;
  }

  @GetMapping("/dashboard")
  public DashboardResponse dashboard() {
    return dashboardService.dashboard();
  }

  @GetMapping("/stats")
  public StatsResponse stats(
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(required = false) Long itemId,
      @RequestParam(required = false) String period) {
    return statsService.stats(from, to, itemId, period);
  }
}
