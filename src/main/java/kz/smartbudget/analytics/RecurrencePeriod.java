package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public enum RecurrencePeriod {
    WEEKLY(7, 1),
    MONTHLY(30, 3);

    private static final BigDecimal WEEKS_PER_YEAR = BigDecimal.valueOf(52);
    private static final BigDecimal MONTHS_PER_YEAR = BigDecimal.valueOf(12);

    private final int typicalDays;
    private final int toleranceDays;

    RecurrencePeriod(int typicalDays, int toleranceDays) {
        this.typicalDays = typicalDays;
        this.toleranceDays = toleranceDays;
    }

    public boolean matchesInterval(double medianIntervalDays) {
        return Math.abs(medianIntervalDays - typicalDays) <= toleranceDays;
    }

    public LocalDate advance(LocalDate date) {
        return this == WEEKLY ? date.plusWeeks(1) : date.plusMonths(1);
    }

    public BigDecimal monthlyCost(BigDecimal payment) {
        return this == WEEKLY
                ? payment.multiply(WEEKS_PER_YEAR).divide(MONTHS_PER_YEAR, 2, RoundingMode.HALF_UP)
                : payment;
    }
}
