package kz.smartbudget.analytics;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;

/**
 * Flags amounts far above the merchant's own median: modified z-score 0.6745 * (x - median) / MAD above 3.5
 * (Iglewicz and Hoaglin). A category baseline would flag every big Zara order as odd next to a Kaspi top-up;
 * merchants with fewer than 20 payments have no stable baseline and are skipped.
 */
public final class RobustZScoreRule implements AnomalyRule {

    private static final int MIN_MERCHANT_PAYMENTS = 20;
    private static final double SCALE_TO_STANDARD_DEVIATION = 0.6745;
    private static final double THRESHOLD = 3.5;

    @Override
    public List<Anomaly> findAnomalies(List<Transaction> transactions) {
        return transactions.stream()
                .collect(Collectors.groupingBy(transaction -> MerchantNames.keyOf(transaction.merchant())))
                .values().stream()
                .filter(payments -> payments.size() >= MIN_MERCHANT_PAYMENTS)
                .flatMap(this::findHighOutliers)
                .toList();
    }

    private Stream<Anomaly> findHighOutliers(List<Transaction> merchantPayments) {
        List<Double> amounts = merchantPayments.stream()
                .map(transaction -> transaction.amountKzt().doubleValue())
                .toList();
        double median = RobustStatistics.median(amounts);
        double deviation = RobustStatistics.medianAbsoluteDeviation(amounts, median);
        if (deviation == 0) {
            return Stream.empty();
        }
        return merchantPayments.stream()
                .filter(transaction -> SCALE_TO_STANDARD_DEVIATION
                        * (transaction.amountKzt().doubleValue() - median) / deviation > THRESHOLD)
                .map(transaction -> new Anomaly(transaction, AnomalyReason.HIGH_AMOUNT));
    }
}
