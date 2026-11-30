package kz.smartbudget.analytics;

import java.math.BigDecimal;

/** Tenge totals; {@code expensesKzt} leaves taxes out, they are counted once in {@code taxesKzt}. */
public record ProfitAndLoss(BigDecimal incomeKzt, BigDecimal expensesKzt, BigDecimal taxesKzt) {

    public BigDecimal profitKzt() {
        return incomeKzt.subtract(expensesKzt).subtract(taxesKzt);
    }

    public boolean isLoss() {
        return profitKzt().signum() < 0;
    }
}
