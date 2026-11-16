package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.SortedMap;

public record DashboardSummary(
        BigDecimal totalKzt,
        int transactionCount,
        BigDecimal averagePerMonthKzt,
        SortedMap<YearMonth, BigDecimal> monthlyTotals,
        List<CategoryShare> categoryShares,
        List<MerchantTotal> topMerchants) {

    public boolean isEmpty() {
        return transactionCount == 0;
    }
}
