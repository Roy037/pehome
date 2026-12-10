package vn.hoidanit.jobhunter.domain.response;

import java.util.List;

/** Paid revenue between two days (Vietnam time). Money is VND. */
public record ResRevenueDTO(long total, long paidOrders, List<ResAdminStatsDTO.PlanSales> byPlan, List<Point> points) {
    /** period is "YYYY-MM-DD" for ranges up to 31 days, otherwise "YYYY-MM"; empty periods are included. */
    public record Point(String period, long revenue) {
    }
}
