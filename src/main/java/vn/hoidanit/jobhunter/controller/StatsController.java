package vn.hoidanit.jobhunter.controller;

import java.time.LocalDate;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.hoidanit.jobhunter.domain.response.ResAdminStatsDTO;
import vn.hoidanit.jobhunter.domain.response.ResRevenueDTO;
import vn.hoidanit.jobhunter.service.StatsService;
import vn.hoidanit.jobhunter.util.annotation.ApiMessage;
import vn.hoidanit.jobhunter.util.error.IdInvalidException;

@RestController
@RequestMapping("/api/v1")
public class StatsController {
    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    // SUPER_ADMIN only (permission STATS), so the numbers are platform-wide by design.
    @GetMapping("/admin/stats")
    @ApiMessage("Platform statistics")
    public ResponseEntity<ResAdminStatsDTO> stats() {
        return ResponseEntity.ok(this.statsService.overview());
    }

    @GetMapping("/admin/stats/revenue")
    @ApiMessage("Revenue between two dates")
    public ResponseEntity<ResRevenueDTO> revenue(@RequestParam LocalDate from, @RequestParam LocalDate to)
            throws IdInvalidException {
        if (from.isAfter(to)) {
            throw new IdInvalidException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        }
        if (from.plusYears(5).isBefore(to)) {
            throw new IdInvalidException("Chỉ xem được tối đa 5 năm một lần.");
        }
        return ResponseEntity.ok(this.statsService.revenue(from, to));
    }
}
