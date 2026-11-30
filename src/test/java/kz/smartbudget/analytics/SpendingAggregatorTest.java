package kz.smartbudget.analytics;

import static kz.smartbudget.analytics.TestTransactions.income;
import static kz.smartbudget.analytics.TestTransactions.kzt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import org.junit.jupiter.api.Test;

class SpendingAggregatorTest {

    private final SpendingAggregator aggregator = new SpendingAggregator();

    private final List<Transaction> sample = List.of(
            kzt("R1", "2026-01-10", "Magnum", Category.GROCERIES, "1000"),
            kzt("R2", "2026-01-20", "MAGNUM", Category.GROCERIES, "500"),
            kzt("R3", "2026-02-05", "Beeline", Category.TELECOM, "4500"));

    @Test
    void totalsEverything() {
        assertEquals(new BigDecimal("6000.00"), aggregator.totalKzt(sample));
    }

    @Test
    void groupsByMonthInCalendarOrder() {
        var monthly = aggregator.totalByMonth(sample);

        assertEquals(List.of(YearMonth.of(2026, 1), YearMonth.of(2026, 2)), List.copyOf(monthly.keySet()));
        assertEquals(new BigDecimal("1500.00"), monthly.get(YearMonth.of(2026, 1)));
        assertEquals(new BigDecimal("4500.00"), monthly.get(YearMonth.of(2026, 2)));
    }

    @Test
    void ordersCategoriesByTotalDescending() {
        var byCategory = aggregator.totalByCategory(sample);

        assertEquals(List.of(Category.TELECOM, Category.GROCERIES), List.copyOf(byCategory.keySet()));
    }

    @Test
    void mergesMerchantSpellingsAndRanksByTotal() {
        List<MerchantTotal> top = aggregator.topMerchants(sample, 10);

        assertEquals(2, top.size());
        assertEquals("Beeline", top.get(0).merchant());
        assertEquals("Magnum", top.get(1).merchant());
        assertEquals(2, top.get(1).transactionCount());
        assertEquals(new BigDecimal("1500.00"), top.get(1).totalKzt());
    }

    @Test
    void topMerchantsRespectsLimit() {
        assertEquals(1, aggregator.topMerchants(sample, 1).size());
    }

    @Test
    void summaryHoldsAverageAndPercentShares() {
        DashboardSummary summary = aggregator.summarize(sample);

        assertEquals(3, summary.transactionCount());
        assertEquals(new BigDecimal("3000.00"), summary.averagePerMonthKzt());
        assertEquals(new BigDecimal("75.0"), summary.categoryShares().get(0).percent());
        assertEquals(new BigDecimal("25.0"), summary.categoryShares().get(1).percent());
    }

    @Test
    void summaryLeavesIncomeOut() {
        List<Transaction> withIncome = Stream.concat(sample.stream(),
                Stream.of(income(TestTransactions.ACCOUNT, "R4", "2026-02-10", "Kaspi Pay", "900000"))).toList();

        DashboardSummary summary = aggregator.summarize(withIncome);

        assertEquals(3, summary.transactionCount());
        assertEquals(new BigDecimal("6000.00"), summary.totalKzt());
    }

    @Test
    void emptyInputGivesEmptySummaryWithoutDividingByZero() {
        DashboardSummary summary = aggregator.summarize(List.of());

        assertTrue(summary.isEmpty());
        assertEquals(BigDecimal.ZERO, summary.totalKzt());
        assertEquals(BigDecimal.ZERO, summary.averagePerMonthKzt());
        assertTrue(summary.categoryShares().isEmpty());
    }
}
