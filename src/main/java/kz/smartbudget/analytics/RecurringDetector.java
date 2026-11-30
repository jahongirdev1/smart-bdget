package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;

/**
 * A merchant is recurring when it has at least three expense payments, the median gap fits a weekly or monthly rhythm,
 * and at least 80% of payments are within 5% of the median amount.
 */
public final class RecurringDetector {

    private static final int MIN_OCCURRENCES = 3;
    private static final double AMOUNT_TOLERANCE = 0.05;
    private static final double MIN_STABLE_SHARE = 0.8;

    public List<RecurringPayment> detectRecurringPayments(List<Transaction> transactions) {
        return transactions.stream()
                .filter(Transaction::isExpense)
                .collect(Collectors.groupingBy(transaction -> MerchantNames.keyOf(transaction.merchant())))
                .values().stream()
                .filter(group -> group.size() >= MIN_OCCURRENCES)
                .flatMap(this::detectInMerchantGroup)
                .sorted(Comparator.comparing(RecurringPayment::monthlyCostKzt).reversed())
                .toList();
    }

    private Stream<RecurringPayment> detectInMerchantGroup(List<Transaction> group) {
        List<Transaction> byDate = group.stream()
                .sorted(Comparator.comparing(Transaction::bookedOn).thenComparing(Transaction::reference))
                .toList();
        double medianIntervalDays = RobustStatistics.median(intervalsInDays(byDate));
        double medianAmount = RobustStatistics.median(
                group.stream().map(transaction -> transaction.amountKzt().doubleValue()).toList());
        long stablePayments = group.stream()
                .filter(transaction -> Math.abs(transaction.amountKzt().doubleValue() - medianAmount)
                        <= medianAmount * AMOUNT_TOLERANCE)
                .count();
        boolean stableAmounts = stablePayments >= group.size() * MIN_STABLE_SHARE;
        return Arrays.stream(RecurrencePeriod.values())
                .filter(period -> stableAmounts && period.matchesInterval(medianIntervalDays))
                .limit(1)
                .map(period -> buildPayment(period, byDate, medianAmount));
    }

    private static RecurringPayment buildPayment(RecurrencePeriod period, List<Transaction> byDate,
                                                 double medianAmount) {
        LocalDate lastPaidOn = byDate.get(byDate.size() - 1).bookedOn();
        BigDecimal typicalAmount = BigDecimal.valueOf(medianAmount).setScale(2, RoundingMode.HALF_UP);
        return new RecurringPayment(
                byDate.get(0).merchant(),
                period,
                typicalAmount,
                byDate.size(),
                lastPaidOn,
                period.advance(lastPaidOn),
                period.monthlyCost(typicalAmount));
    }

    private static List<Double> intervalsInDays(List<Transaction> byDate) {
        return IntStream.range(1, byDate.size())
                .mapToObj(index -> (double) ChronoUnit.DAYS.between(
                        byDate.get(index - 1).bookedOn(), byDate.get(index).bookedOn()))
                .toList();
    }
}
