package kz.smartbudget.analytics;

import static kz.smartbudget.analytics.TestTransactions.OTHER_ACCOUNT;
import static kz.smartbudget.analytics.TestTransactions.income;
import static kz.smartbudget.analytics.TestTransactions.kzt;
import static kz.smartbudget.analytics.TestTransactions.onAccount;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import org.junit.jupiter.api.Test;

class AnomalyRulesTest {

    private static List<String> referencesOf(List<Anomaly> anomalies) {
        return anomalies.stream().map(anomaly -> anomaly.transaction().reference()).toList();
    }

    private static List<Transaction> groceries(int count, String firstAmount) {
        return IntStream.range(0, count)
                .mapToObj(index -> kzt("g" + index, "2026-01-10", "Magnum", Category.GROCERIES,
                        String.valueOf(Integer.parseInt(firstAmount) + 10 * index)))
                .toList();
    }

    @Test
    void zScoreFlagsOnlyTheHugeAmountForAMerchant() {
        List<Transaction> all = Stream.concat(groceries(25, "1000").stream(),
                Stream.of(kzt("big", "2026-01-11", "Magnum", Category.GROCERIES, "50000"))).toList();

        List<Anomaly> found = new RobustZScoreRule().findAnomalies(all);

        assertEquals(List.of("big"), referencesOf(found));
        assertEquals(AnomalyReason.HIGH_AMOUNT, found.get(0).reason());
    }

    @Test
    void zScoreIgnoresAnAmountThatIsNormalForAnotherMerchantInTheSameCategory() {
        List<Transaction> all = Stream.concat(groceries(25, "1000").stream(),
                IntStream.range(0, 25).mapToObj(index -> kzt("z" + index, "2026-01-10", "Galmart",
                        Category.GROCERIES, String.valueOf(40000 + 100 * index)))).toList();

        assertTrue(new RobustZScoreRule().findAnomalies(all).isEmpty());
    }

    @Test
    void zScoreSkipsMerchantsWithFewerThanTwentyPayments() {
        List<Transaction> all = Stream.concat(groceries(10, "1000").stream(),
                Stream.of(kzt("big", "2026-01-11", "Magnum", Category.GROCERIES, "50000"))).toList();

        assertTrue(new RobustZScoreRule().findAnomalies(all).isEmpty());
    }

    @Test
    void zScoreSkipsMerchantWhereEveryAmountIsIdentical() {
        List<Transaction> all = IntStream.range(0, 30)
                .mapToObj(index -> kzt("s" + index, "2026-01-10", "Magnum", Category.GROCERIES, "1000"))
                .toList();

        assertTrue(new RobustZScoreRule().findAnomalies(all).isEmpty());
    }

    @Test
    void duplicateRuleFlagsLaterCopyOneDayApart() {
        List<Transaction> all = List.of(
                kzt("A", "2026-01-10", "Glovo", Category.DINING, "5000"),
                kzt("B", "2026-01-11", "Glovo", Category.DINING, "5000"));

        assertEquals(List.of("B"), referencesOf(new DuplicateChargeRule().findAnomalies(all)));
    }

    @Test
    void duplicateRuleFlagsSameDayCopyWithLaterReference() {
        List<Transaction> all = List.of(
                kzt("B", "2026-01-10", "Glovo", Category.DINING, "5000"),
                kzt("A", "2026-01-10", "Glovo", Category.DINING, "5000"));

        assertEquals(List.of("B"), referencesOf(new DuplicateChargeRule().findAnomalies(all)));
    }

    @Test
    void duplicateRuleIgnoresTwoDaysApartSmallAmountsOtherAccountAndOtherAmount() {
        List<Transaction> all = List.of(
                kzt("A", "2026-01-10", "Glovo", Category.DINING, "5000"),
                kzt("B", "2026-01-12", "Glovo", Category.DINING, "5000"),
                kzt("C", "2026-02-10", "Glovo", Category.DINING, "2999"),
                kzt("D", "2026-02-10", "Glovo", Category.DINING, "2999"),
                kzt("E", "2026-03-10", "Glovo", Category.DINING, "6000"),
                onAccount(OTHER_ACCOUNT, "F", "2026-03-10", "Glovo", Category.DINING, "6000"),
                kzt("G", "2026-04-10", "Glovo", Category.DINING, "7000"),
                kzt("H", "2026-04-10", "Glovo", Category.DINING, "7001"));

        assertTrue(new DuplicateChargeRule().findAnomalies(all).isEmpty());
    }

    @Test
    void duplicateRuleTreatsDifferentSpellingsAsTheSameMerchant() {
        List<Transaction> all = List.of(
                kzt("A", "2026-01-10", "GLOVO", Category.DINING, "5000"),
                kzt("B", "2026-01-10", "Glovo", Category.DINING, "5000"));

        assertEquals(List.of("B"), referencesOf(new DuplicateChargeRule().findAnomalies(all)));
    }

    @Test
    void newMerchantRuleFlagsSingleLargePaymentOnly() {
        List<Transaction> all = List.of(
                kzt("big", "2026-01-10", "Air Astana", Category.TRAVEL, "300000"),
                kzt("justBelow", "2026-01-10", "Sunlight", Category.SHOPPING, "199999"),
                kzt("t1", "2026-01-10", "Technodom", Category.SHOPPING, "300000"),
                kzt("t2", "2026-02-10", "TECHNODOM", Category.SHOPPING, "300000"));

        assertEquals(List.of("big"), referencesOf(new NewMerchantLargeRule().findAnomalies(all)));
    }

    @Test
    void detectorNeverFlagsIncome() {
        Transaction expense = kzt("expense", "2026-01-10", "Air Astana", Category.TRAVEL, "300000");
        Transaction received = income(TestTransactions.ACCOUNT, "income", "2026-01-10", "Kaspi Pay", "900000");

        List<FlaggedTransaction> flagged = new AnomalyDetector(List.of(new NewMerchantLargeRule()))
                .detectAnomalies(List.of(expense, received));

        assertEquals(List.of("expense"), flagged.stream().map(item -> item.transaction().reference()).toList());
    }

    @Test
    void detectorShowsATransactionOnceWithAllItsReasonsLargestFirst() {
        Transaction large = kzt("large", "2026-01-10", "Air Astana", Category.TRAVEL, "300000");
        Transaction small = kzt("small", "2026-01-10", "Glovo", Category.DINING, "5000");
        AnomalyRule first = transactions -> List.of(
                new Anomaly(small, AnomalyReason.DUPLICATE_CHARGE), new Anomaly(large, AnomalyReason.HIGH_AMOUNT));
        AnomalyRule second = transactions -> List.of(new Anomaly(large, AnomalyReason.NEW_MERCHANT_LARGE));

        List<FlaggedTransaction> flagged =
                new AnomalyDetector(List.of(first, second)).detectAnomalies(List.of(large, small));

        assertEquals(2, flagged.size());
        assertEquals("large", flagged.get(0).transaction().reference());
        assertEquals(List.of(AnomalyReason.HIGH_AMOUNT, AnomalyReason.NEW_MERCHANT_LARGE), flagged.get(0).reasons());
        assertEquals(List.of(AnomalyReason.DUPLICATE_CHARGE), flagged.get(1).reasons());
    }
}
