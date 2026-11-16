package kz.smartbudget.web;

import java.math.BigDecimal;
import java.util.List;
import kz.smartbudget.analytics.CategoryShare;
import kz.smartbudget.analytics.DashboardSummary;

public record DashboardPage(
        DashboardSummary summary,
        List<MonthColumn> months,
        List<AxisTick> ticks,
        List<CategoryBar> categories) {

    /** {@code heightPercent} is relative to the axis ceiling. */
    public record MonthColumn(String label, BigDecimal totalKzt, String amountText, double heightPercent) {
    }

    public record AxisTick(String label, double positionPercent) {
    }

    /** {@code widthPercent} is relative to the largest category. */
    public record CategoryBar(CategoryShare share, double widthPercent) {
    }
}
