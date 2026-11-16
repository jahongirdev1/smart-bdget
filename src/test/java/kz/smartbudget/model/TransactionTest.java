package kz.smartbudget.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class TransactionTest {

    private static final Account ACCOUNT = new Account(new Iban("KZ86125KZT5004100100"), "Main card");

    private static Transaction.Builder validBuilder() {
        return Transaction.builder()
                .reference("CSV-000001")
                .account(ACCOUNT)
                .bookedOn(LocalDate.of(2026, 1, 14))
                .original(new Money(new BigDecimal("1450"), Currency.getInstance("KZT")))
                .amountKzt(new BigDecimal("1450"))
                .merchant("  Magnum ");
    }

    @Test
    void trimsMerchantAndStartsUncategorized() {
        Transaction transaction = validBuilder().build();

        assertEquals("Magnum", transaction.merchant());
        assertEquals(Category.UNCATEGORIZED, transaction.category());
    }

    @Test
    void withCategoryReturnsCopyAndKeepsOriginal() {
        Transaction original = validBuilder().build();

        Transaction categorized = original.withCategory(Category.GROCERIES);

        assertEquals(Category.GROCERIES, categorized.category());
        assertEquals(Category.UNCATEGORIZED, original.category());
    }

    @Test
    void rejectsBlankMerchant() {
        assertThrows(IllegalArgumentException.class, () -> validBuilder().merchant("   ").build());
    }

    @Test
    void rejectsMissingAccount() {
        assertThrows(NullPointerException.class, () -> validBuilder().account(null).build());
    }

    @Test
    void accountEqualityFollowsIbanOnly() {
        Account sameIbanOtherLabel = new Account(new Iban("KZ86125KZT5004100100"), "Savings");

        assertEquals(ACCOUNT, sameIbanOtherLabel);
    }
}
