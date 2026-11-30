package kz.smartbudget.analytics;

import static kz.smartbudget.analytics.TestTransactions.income;
import static kz.smartbudget.analytics.TestTransactions.kzt;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import org.junit.jupiter.api.Test;

class CategorizerTest {

    private final Categorizer categorizer =
            new Categorizer(List.of(new IncomeStrategy(), KeywordStrategy.loadFromClasspath(), new OtherFallbackStrategy()));

    private Category categoryOf(String merchant) {
        return categorizer.categorize(kzt("R1", "2026-01-10", merchant, Category.UNCATEGORIZED, "100"));
    }

    @Test
    void matchesKnownMerchantsIgnoringCase() {
        assertEquals(Category.GROCERIES, categoryOf("Magnum"));
        assertEquals(Category.TELECOM, categoryOf("BEELINE"));
        assertEquals(Category.TRAVEL, categoryOf("Air Astana"));
    }

    @Test
    void matchesWhenKeywordIsInsideALongerName() {
        assertEquals(Category.GROCERIES, categoryOf("Magnum Cash & Carry Almaty"));
    }

    @Test
    void paymentsToTheTaxAuthorityAreTaxes() {
        assertEquals(Category.TAXES, categoryOf("УГД по Алмалинскому району"));
        assertEquals(Category.TAXES, categoryOf("KGD Almaty"));
    }

    @Test
    void incomeIsIncomeWhateverThePayerIsCalled() {
        assertEquals(Category.INCOME,
                categorizer.categorize(income(TestTransactions.ACCOUNT, "R1", "2026-01-10", "Magnum", "100")));
    }

    @Test
    void fallsBackToOtherForUnknownMerchant() {
        assertEquals(Category.OTHER, categoryOf("Random Corner Shop"));
    }

    @Test
    void categorizeAllReturnsCopiesAndKeepsInputUntouched() {
        Transaction original = kzt("R1", "2026-01-10", "Magnum", Category.UNCATEGORIZED, "100");

        List<Transaction> categorized = categorizer.categorizeAll(List.of(original));

        assertEquals(Category.GROCERIES, categorized.get(0).category());
        assertEquals(Category.UNCATEGORIZED, original.category());
    }

    @Test
    void emptyStrategyListLeavesTransactionsUncategorized() {
        Categorizer empty = new Categorizer(List.of());

        assertEquals(Category.UNCATEGORIZED,
                empty.categorize(kzt("R1", "2026-01-10", "Magnum", Category.UNCATEGORIZED, "100")));
    }
}
