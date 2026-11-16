package kz.smartbudget.analytics;

import static kz.smartbudget.analytics.TestTransactions.kzt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import org.junit.jupiter.api.Test;

class RecurringDetectorTest {

    private final RecurringDetector detector = new RecurringDetector();

    private static List<Transaction> series(String merchant, String firstDate, int count, int stepDays, String amount) {
        LocalDate start = LocalDate.parse(firstDate);
        return IntStream.range(0, count)
                .mapToObj(index -> kzt(merchant + "-" + index, start.plusDays((long) index * stepDays).toString(),
                        merchant, Category.OTHER, amount))
                .toList();
    }

    private static List<Transaction> monthly(String merchant, int count, String amount) {
        LocalDate start = LocalDate.of(2026, 1, 5);
        return IntStream.range(0, count)
                .mapToObj(index -> kzt(merchant + "-" + index, start.plusMonths(index).toString(), merchant,
                        Category.TELECOM, amount))
                .toList();
    }

    @Test
    void detectsMonthlyPaymentWithNextDateAndCost() {
        List<RecurringPayment> found = detector.detectRecurringPayments(monthly("Beeline", 6, "4500"));

        assertEquals(1, found.size());
        RecurringPayment payment = found.get(0);
        assertEquals(RecurrencePeriod.MONTHLY, payment.period());
        assertEquals(6, payment.occurrences());
        assertEquals(LocalDate.of(2026, 6, 5), payment.lastPaidOn());
        assertEquals(LocalDate.of(2026, 7, 5), payment.nextExpectedOn());
        assertEquals(new BigDecimal("4500.00"), payment.typicalAmountKzt());
        assertEquals(new BigDecimal("4500.00"), payment.monthlyCostKzt());
    }

    @Test
    void detectsWeeklyPaymentAndConvertsToMonthlyCost() {
        List<RecurringPayment> found =
                detector.detectRecurringPayments(series("Aqua Delivery", "2026-01-03", 8, 7, "1500"));

        assertEquals(RecurrencePeriod.WEEKLY, found.get(0).period());
        assertEquals(new BigDecimal("6500.00"), found.get(0).monthlyCostKzt());
        assertEquals(LocalDate.of(2026, 2, 28), found.get(0).nextExpectedOn());
    }

    @Test
    void toleratesOneOutlierAmountInSix() {
        List<Transaction> payments = Stream.concat(
                monthly("Beeline", 5, "4500").stream(),
                Stream.of(kzt("odd", "2026-06-05", "Beeline", Category.TELECOM, "9000"))).toList();

        List<RecurringPayment> found = detector.detectRecurringPayments(payments);

        assertEquals(1, found.size());
        assertEquals(new BigDecimal("4500.00"), found.get(0).typicalAmountKzt());
    }

    @Test
    void ignoresMerchantWhoseAmountsKeepChanging() {
        List<Transaction> payments = IntStream.range(0, 6)
                .mapToObj(index -> kzt("p" + index, LocalDate.of(2026, 1, 5).plusMonths(index).toString(),
                        "Magnum", Category.GROCERIES, String.valueOf(1000 * (index + 1))))
                .toList();

        assertTrue(detector.detectRecurringPayments(payments).isEmpty());
    }

    @Test
    void ignoresFewerThanThreePayments() {
        assertTrue(detector.detectRecurringPayments(monthly("Beeline", 2, "4500")).isEmpty());
    }

    @Test
    void ignoresDailyPurchasesEvenWithIdenticalAmounts() {
        assertTrue(detector.detectRecurringPayments(series("Coffee", "2026-01-01", 10, 1, "1200")).isEmpty());
    }

    @Test
    void mergesDifferentSpellingsOfOneMerchant() {
        List<Transaction> payments = List.of(
                kzt("a", "2026-01-05", "BEELINE", Category.TELECOM, "4500"),
                kzt("b", "2026-02-05", "Beeline", Category.TELECOM, "4500"),
                kzt("c", "2026-03-05", "beeline", Category.TELECOM, "4500"));

        List<RecurringPayment> found = detector.detectRecurringPayments(payments);

        assertEquals(1, found.size());
        assertEquals(3, found.get(0).occurrences());
    }

    @Test
    void ordersByMonthlyCostDescending() {
        List<Transaction> payments = Stream.concat(
                monthly("Beeline", 4, "4500").stream(),
                series("Aqua Delivery", "2026-01-03", 8, 7, "1500").stream()).toList();

        List<RecurringPayment> found = detector.detectRecurringPayments(payments);

        assertEquals(List.of("Aqua Delivery", "Beeline"), found.stream().map(RecurringPayment::merchant).toList());
    }
}
