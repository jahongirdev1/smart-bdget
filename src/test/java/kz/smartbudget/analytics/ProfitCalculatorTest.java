package kz.smartbudget.analytics;

import static kz.smartbudget.analytics.TestTransactions.ACCOUNT;
import static kz.smartbudget.analytics.TestTransactions.OTHER_ACCOUNT;
import static kz.smartbudget.analytics.TestTransactions.income;
import static kz.smartbudget.analytics.TestTransactions.onAccount;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import org.junit.jupiter.api.Test;

class ProfitCalculatorTest {

    private final ProfitCalculator calculator = new ProfitCalculator();

    private final List<Transaction> sample = List.of(
            income(ACCOUNT, "i1", "2026-01-10", "Kaspi Pay", "1000000"),
            onAccount(ACCOUNT, "e1", "2026-01-12", "Rent", Category.OTHER, "300000"),
            onAccount(ACCOUNT, "t1", "2026-01-25", "УГД Алмалинский", Category.TAXES, "40000"),
            income(ACCOUNT, "i2", "2026-02-10", "Kaspi Pay", "500000"),
            income(OTHER_ACCOUNT, "i3", "2026-01-10", "Kaspi Pay", "200000"),
            onAccount(OTHER_ACCOUNT, "e2", "2026-01-12", "Rent", Category.OTHER, "350000"));

    @Test
    void profitIsIncomeMinusExpensesMinusTaxesCountingTaxesOnce() {
        ProfitAndLoss total = calculator.summarize(sample);

        assertEquals(new BigDecimal("1700000.00"), total.incomeKzt());
        assertEquals(new BigDecimal("650000.00"), total.expensesKzt());
        assertEquals(new BigDecimal("40000.00"), total.taxesKzt());
        assertEquals(new BigDecimal("1010000.00"), total.profitKzt());
    }

    @Test
    void branchesComeMostProfitableFirstAndALossIsMarked() {
        Map<Account, ProfitAndLoss> byBranch = calculator.summarizeByBranch(sample);

        assertEquals(List.of(ACCOUNT, OTHER_ACCOUNT), List.copyOf(byBranch.keySet()));
        assertEquals(new BigDecimal("1160000.00"), byBranch.get(ACCOUNT).profitKzt());
        assertEquals(new BigDecimal("-150000.00"), byBranch.get(OTHER_ACCOUNT).profitKzt());
        assertFalse(byBranch.get(ACCOUNT).isLoss());
        assertTrue(byBranch.get(OTHER_ACCOUNT).isLoss());
    }

    @Test
    void monthsComeInCalendarOrder() {
        var byMonth = calculator.summarizeByMonth(sample);

        assertEquals(List.of(YearMonth.of(2026, 1), YearMonth.of(2026, 2)), List.copyOf(byMonth.keySet()));
        assertEquals(new BigDecimal("510000.00"), byMonth.get(YearMonth.of(2026, 1)).profitKzt());
        assertEquals(new BigDecimal("500000.00"), byMonth.get(YearMonth.of(2026, 2)).profitKzt());
    }

    @Test
    void noRowsMeansZeroEverywhere() {
        assertEquals(BigDecimal.ZERO, calculator.summarize(List.of()).profitKzt());
    }
}
