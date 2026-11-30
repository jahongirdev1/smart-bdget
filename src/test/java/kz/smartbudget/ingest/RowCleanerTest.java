package kz.smartbudget.ingest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import kz.smartbudget.model.Flow;
import kz.smartbudget.model.Transaction;
import org.junit.jupiter.api.Test;

class RowCleanerTest {

    private static final String IBAN = "KZ86125KZT5004100100";
    private final RowCleaner cleaner = new RowCleaner(new ExchangeRates(Map.of(
            "KZT", BigDecimal.ONE, "USD", new BigDecimal("520"), "EUR", new BigDecimal("600"),
            "RUB", new BigDecimal("6.2"))));

    private RowOutcome cleanFields(String... fields) {
        return cleaner.clean(new RawRow(2, String.join(",", fields), List.of(fields)));
    }

    private Transaction accepted(String... fields) {
        return assertInstanceOf(RowOutcome.Accepted.class, cleanFields(fields)).transaction();
    }

    private void assertRejected(RejectionReason expected, String... fields) {
        assertEquals(expected, assertInstanceOf(RowOutcome.Rejected.class, cleanFields(fields)).reason());
    }

    @Test
    void readsThreeDateFormatsDayFirst() {
        assertEquals(LocalDate.of(2026, 1, 2), accepted("R1", "02.01.2026", IBAN, "-100", "KZT", "Magnum").bookedOn());
        assertEquals(LocalDate.of(2026, 1, 2), accepted("R1", "2026-01-02", IBAN, "-100", "KZT", "Magnum").bookedOn());
        assertEquals(LocalDate.of(2026, 1, 2), accepted("R1", "02/01/2026", IBAN, "-100", "KZT", "Magnum").bookedOn());
    }

    @Test
    void readsSpacedCommaAmountWithMinusAsExpense() {
        Transaction transaction = accepted("R1", "2026-01-02", IBAN, "-12 500,50", "KZT", "Magnum");

        assertEquals(new BigDecimal("12500.50"), transaction.original().amount());
        assertEquals(Flow.EXPENSE, transaction.flow());
    }

    @Test
    void readsAmountWithoutMinusOrWithPlusAsIncome() {
        Transaction unsigned = accepted("R1", "2026-01-02", IBAN, "350000.00", "KZT", "Kaspi Pay");
        Transaction plus = accepted("R2", "2026-01-02", IBAN, "+350 000,00", "KZT", "Kaspi Pay");

        assertEquals(Flow.INCOME, unsigned.flow());
        assertEquals(Flow.INCOME, plus.flow());
        assertEquals(new BigDecimal("350000.00"), plus.original().amount());
    }

    @Test
    void convertsForeignCurrencyAtFixedRate() {
        Transaction transaction = accepted("R1", "2026-01-02", IBAN, "10.00", "$", "Steam");

        assertEquals("USD", transaction.original().currency().getCurrencyCode());
        assertEquals(new BigDecimal("5200.00"), transaction.amountKzt());
    }

    @Test
    void acceptsSpacedIbanAndNormalizesMerchantCase() {
        Transaction transaction = accepted("R1", "2026-01-02", "KZ86 125K ZT50 0410 0100", "-5", "kzt", "  MAGNUM ");

        assertEquals(IBAN, transaction.account().iban().value());
        assertEquals("Magnum", transaction.merchant());
    }

    @Test
    void keepsMixedCaseMerchant() {
        assertEquals("inDrive", accepted("R1", "2026-01-02", IBAN, "-5", "KZT", "inDrive").merchant());
    }

    @Test
    void rejectsEachDefectWithItsReason() {
        assertRejected(RejectionReason.EMPTY_ROW, "", "", "", "", "", "");
        assertRejected(RejectionReason.EMPTY_ROW);
        assertRejected(RejectionReason.REPEATED_HEADER, "reference", "date", "account", "amount", "currency", "merchant");
        assertRejected(RejectionReason.WRONG_COLUMNS, "R1", "2026-01-02", IBAN, "-5");
        assertRejected(RejectionReason.MISSING_REFERENCE, " ", "2026-01-02", IBAN, "-5", "KZT", "Magnum");
        assertRejected(RejectionReason.BAD_DATE, "R1", "31.02.2026", IBAN, "-5", "KZT", "Magnum");
        assertRejected(RejectionReason.BAD_DATE, "R1", "2026-13-45", IBAN, "-5", "KZT", "Magnum");
        assertRejected(RejectionReason.BAD_ACCOUNT, "R1", "2026-01-02", "KZ87125KZT5004100100", "-5", "KZT", "Magnum");
        assertRejected(RejectionReason.BAD_AMOUNT, "R1", "2026-01-02", IBAN, "12.5.3", "KZT", "Magnum");
        assertRejected(RejectionReason.BAD_AMOUNT, "R1", "2026-01-02", IBAN, "--", "KZT", "Magnum");
        assertRejected(RejectionReason.BAD_CURRENCY, "R1", "2026-01-02", IBAN, "-5", "XXX", "Magnum");
        assertRejected(RejectionReason.MISSING_MERCHANT, "R1", "2026-01-02", IBAN, "-5", "KZT", "  ");
    }
}
