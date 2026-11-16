package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringPayment(
        String merchant,
        RecurrencePeriod period,
        BigDecimal typicalAmountKzt,
        int occurrences,
        LocalDate lastPaidOn,
        LocalDate nextExpectedOn,
        BigDecimal monthlyCostKzt) {
}
