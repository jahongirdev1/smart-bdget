package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;

/** Flags the later copy of a charge: same account, merchant and amount at most one day apart, another reference. */
public final class DuplicateChargeRule implements AnomalyRule {

    private static final BigDecimal MIN_AMOUNT_KZT = new BigDecimal("3000");
    private static final long MAX_GAP_DAYS = 1;

    private record ChargeKey(String merchantKey, BigDecimal amountKzt, Account account) {
    }

    @Override
    public List<Anomaly> findAnomalies(List<Transaction> transactions) {
        return transactions.stream()
                .filter(transaction -> transaction.amountKzt().compareTo(MIN_AMOUNT_KZT) >= 0)
                .collect(Collectors.groupingBy(transaction -> new ChargeKey(
                        MerchantNames.keyOf(transaction.merchant()), transaction.amountKzt(), transaction.account())))
                .values().stream()
                .flatMap(this::findLaterCopies)
                .toList();
    }

    private Stream<Anomaly> findLaterCopies(List<Transaction> sameCharge) {
        List<Transaction> byDate = sameCharge.stream()
                .sorted(Comparator.comparing(Transaction::bookedOn).thenComparing(Transaction::reference))
                .toList();
        return IntStream.range(1, byDate.size())
                .filter(index -> ChronoUnit.DAYS.between(
                        byDate.get(index - 1).bookedOn(), byDate.get(index).bookedOn()) <= MAX_GAP_DAYS)
                .mapToObj(index -> new Anomaly(byDate.get(index), AnomalyReason.DUPLICATE_CHARGE));
    }
}
