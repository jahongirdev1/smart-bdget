package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;

/** Flags a big payment to a merchant that appears exactly once in the whole statement. */
public final class NewMerchantLargeRule implements AnomalyRule {

    private static final BigDecimal LARGE_AMOUNT_KZT = new BigDecimal("200000");

    @Override
    public List<Anomaly> findAnomalies(List<Transaction> transactions) {
        Map<String, Long> paymentsPerMerchant = transactions.stream().collect(
                Collectors.groupingBy(transaction -> MerchantNames.keyOf(transaction.merchant()),
                        Collectors.counting()));
        return transactions.stream()
                .filter(transaction -> paymentsPerMerchant.get(MerchantNames.keyOf(transaction.merchant())) == 1)
                .filter(transaction -> transaction.amountKzt().compareTo(LARGE_AMOUNT_KZT) >= 0)
                .map(transaction -> new Anomaly(transaction, AnomalyReason.NEW_MERCHANT_LARGE))
                .toList();
    }
}
