package vn.hoidanit.jobhunter.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import vn.hoidanit.jobhunter.domain.response.ResAdminStatsDTO;
import vn.hoidanit.jobhunter.domain.response.ResRevenueDTO;
import vn.hoidanit.jobhunter.util.constant.EmployerProductEnum;
import vn.hoidanit.jobhunter.util.constant.PlanEnum;

/** Revenue between two days, bucketed in Vietnam time. */
class RevenueRangeTests {
    private static Object[] order(String paidAt, long amount, Enum<?> item) {
        return item instanceof PlanEnum
                ? new Object[] { Instant.parse(paidAt), amount, item, null }
                : new Object[] { Instant.parse(paidAt), amount, null, item };
    }

    private static List<String> periods(ResRevenueDTO revenue) {
        return revenue.points().stream().map(ResRevenueDTO.Point::period).toList();
    }

    private static ResAdminStatsDTO.PlanSales sales(ResRevenueDTO revenue, Enum<?> item) {
        return revenue.byPlan().stream().filter(s -> s.plan().equals(item.name())).findFirst().orElseThrow();
    }

    @Test
    void aShortRangeIsDailyAndUsesVietnamTime() {
        ResRevenueDTO revenue = StatsService.revenue(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), List.of(
                order("2026-12-01T02:00:00Z", 99_000, EmployerProductEnum.JOB_PIN_7),
                // 18:30 UTC on the 6th is 01:30 on the 7th in Vietnam
                order("2026-12-06T18:30:00Z", 149_000, PlanEnum.PREMIUM)));

        assertEquals(7, revenue.points().size());
        assertEquals("2026-12-01", periods(revenue).get(0));
        assertEquals(99_000, revenue.points().get(0).revenue());
        assertEquals(0, revenue.points().get(5).revenue());
        assertEquals(149_000, revenue.points().get(6).revenue());
        assertEquals(248_000, revenue.total());
        assertEquals(2, revenue.paidOrders());
        assertEquals(1, sales(revenue, PlanEnum.PREMIUM).orders());
        assertEquals(99_000, sales(revenue, EmployerProductEnum.JOB_PIN_7).amount());
        assertEquals(0, sales(revenue, PlanEnum.BASIC).orders());
    }

    @Test
    void aLongRangeIsMonthlyAndKeepsEmptyMonths() {
        ResRevenueDTO revenue = StatsService.revenue(LocalDate.of(2025, 11, 15), LocalDate.of(2026, 3, 10), List.of(
                order("2026-01-20T05:00:00Z", 49_000, PlanEnum.BASIC),
                order("2026-01-31T20:00:00Z", 499_000, EmployerProductEnum.TALENT_30)));

        assertEquals(List.of("2025-11", "2025-12", "2026-01", "2026-02", "2026-03"), periods(revenue));
        assertEquals(49_000, revenue.points().get(2).revenue());
        assertEquals(499_000, revenue.points().get(3).revenue(), "20:00 UTC on 31 Jan is already February in Vietnam");
        assertEquals(0, revenue.points().get(0).revenue());
    }
}
