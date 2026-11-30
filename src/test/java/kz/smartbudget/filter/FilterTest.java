package kz.smartbudget.filter;

import static kz.smartbudget.analytics.TestTransactions.OTHER_ACCOUNT;
import static kz.smartbudget.analytics.TestTransactions.kzt;
import static kz.smartbudget.analytics.TestTransactions.onAccount;
import static kz.smartbudget.analytics.TestTransactions.usd;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import org.junit.jupiter.api.Test;

class FilterTest {

    private final FilterCatalog catalog = new FilterCatalog();

    private static Transaction at(String reference, String date, String merchant, Category category, String amount) {
        return kzt(reference, date, merchant, category, amount);
    }

    private static List<String> referencesOf(List<Transaction> transactions) {
        return transactions.stream().map(Transaction::reference).toList();
    }

    private final List<Transaction> sample = List.of(
            at("r1", "2026-01-10", "Magnum", Category.GROCERIES, "5000"),
            at("r2", "2026-01-12", "Technodom", Category.SHOPPING, "150000"),
            at("r3", "2026-01-15", "Glovo", Category.DINING, "900"));

    @Test
    void combinatorsAndOrNegateReturnNewFilters() {
        TransactionFilter groceries = TransactionFilter.of(t -> t.category() == Category.GROCERIES);

        assertEquals(List.of("r1"), referencesOf(groceries.apply(sample)));
        assertEquals(List.of("r2", "r3"), referencesOf(groceries.negate().apply(sample)));
        assertEquals(List.of("r1", "r3"),
                referencesOf(groceries.or(t -> t.category() == Category.DINING).apply(sample)));
        assertEquals(List.of(), referencesOf(groceries.and(t -> t.category() == Category.DINING).apply(sample)));
        assertEquals(3, TransactionFilter.all().apply(sample).size());
    }

    @Test
    void largePresetIsStrictlyAboveOneHundredThousand() {
        assertTrue(catalog.presetPredicate("large").test(at("a", "2026-01-10", "X", Category.OTHER, "100000.01")));
        assertFalse(catalog.presetPredicate("large").test(at("b", "2026-01-10", "X", Category.OTHER, "100000")));
    }

    @Test
    void smallPresetIsStrictlyBelowOneThousand() {
        assertTrue(catalog.presetPredicate("small").test(at("a", "2026-01-10", "X", Category.OTHER, "999")));
        assertFalse(catalog.presetPredicate("small").test(at("b", "2026-01-10", "X", Category.OTHER, "1000")));
    }

    @Test
    void foreignPresetMatchesNonTengeCurrencies() {
        assertTrue(catalog.presetPredicate("foreign").test(usd("a", "2026-01-10", "Steam", "10", "5200")));
        assertFalse(catalog.presetPredicate("foreign").test(at("b", "2026-01-10", "X", Category.OTHER, "500")));
    }

    @Test
    void weekendPresetMatchesSaturdayAndSundayOnly() {
        assertTrue(catalog.presetPredicate("weekend").test(at("sat", "2026-01-10", "X", Category.OTHER, "1")));
        assertTrue(catalog.presetPredicate("weekend").test(at("sun", "2026-01-11", "X", Category.OTHER, "1")));
        assertFalse(catalog.presetPredicate("weekend").test(at("mon", "2026-01-12", "X", Category.OTHER, "1")));
    }

    @Test
    void onlinePresetMatchesKnownOnlineShopsIgnoringCase() {
        assertTrue(catalog.presetPredicate("online").test(at("a", "2026-01-10", "WILDBERRIES", Category.SHOPPING, "1")));
        assertFalse(catalog.presetPredicate("online").test(at("b", "2026-01-10", "Magnum", Category.GROCERIES, "1")));
    }

    @Test
    void catalogListsPresetsInDeclarationOrder() {
        assertEquals(List.of("large", "small", "foreign", "weekend", "online"), catalog.presetKeys());
    }

    private static TransactionQuery query(Category category, String min, String max, LocalDate from, LocalDate to,
                                          String merchant, String currency, String preset) {
        return new TransactionQuery(category, min == null ? null : new BigDecimal(min),
                max == null ? null : new BigDecimal(max), from, to, merchant, currency, preset, null);
    }

    @Test
    void branchFilterKeepsOnlyTheAccountWithThatFingerprint() {
        List<Transaction> mixed = List.of(sample.get(0),
                onAccount(OTHER_ACCOUNT, "other", "2026-01-10", "Magnum", Category.GROCERIES, "5000"));
        String fingerprint = OTHER_ACCOUNT.iban().fingerprint();

        TransactionQuery byBranch = new TransactionQuery(null, null, null, null, null, null, null, null, fingerprint);

        assertEquals(List.of("other"), referencesOf(byBranch.toFilter(catalog).apply(mixed)));
    }

    @Test
    void emptyQueryKeepsEverything() {
        assertEquals(3, query(null, null, null, null, null, "", "  ", null).toFilter(catalog).apply(sample).size());
    }

    @Test
    void queryCombinesCategoryAndAmountRangeInclusively() {
        assertEquals(List.of("r1"), referencesOf(
                query(Category.GROCERIES, "5000", "5000", null, null, null, null, null).toFilter(catalog).apply(sample)));
        assertEquals(List.of("r2"), referencesOf(
                query(null, "100000", null, null, null, null, null, null).toFilter(catalog).apply(sample)));
    }

    @Test
    void queryDateRangeIncludesBothEnds() {
        assertEquals(List.of("r1", "r2"), referencesOf(query(null, null, null, LocalDate.of(2026, 1, 10),
                LocalDate.of(2026, 1, 12), null, null, null).toFilter(catalog).apply(sample)));
    }

    @Test
    void queryMerchantIsCaseInsensitiveSubstring() {
        assertEquals(List.of("r2"), referencesOf(
                query(null, null, null, null, null, " TECHNO", null, null).toFilter(catalog).apply(sample)));
    }

    @Test
    void queryCurrencyAndPresetApplyAndUnknownPresetIsIgnored() {
        List<Transaction> mixed = List.of(usd("u", "2026-01-10", "Steam", "10", "5200"), sample.get(0));

        assertEquals(List.of("u"), referencesOf(
                query(null, null, null, null, null, null, "usd", null).toFilter(catalog).apply(mixed)));
        assertEquals(List.of("u"), referencesOf(
                query(null, null, null, null, null, null, null, "foreign").toFilter(catalog).apply(mixed)));
        assertEquals(2, query(null, null, null, null, null, null, null, "nonsense").toFilter(catalog).apply(mixed).size());
    }
}
