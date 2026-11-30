package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Flow;
import kz.smartbudget.model.Iban;
import kz.smartbudget.model.Money;
import kz.smartbudget.model.Transaction;

public final class TestTransactions {

    public static final Account ACCOUNT = new Account(new Iban("KZ86125KZT5004100100"), "Main card");
    public static final Account OTHER_ACCOUNT = new Account(Iban.fromBban("125KZT5004100200"), "Savings card");

    private TestTransactions() {
    }

    public static Transaction kzt(String reference, String date, String merchant, Category category, String amount) {
        return onAccount(ACCOUNT, reference, date, merchant, category, amount);
    }

    public static Transaction onAccount(Account account, String reference, String date, String merchant,
                                        Category category, String amount) {
        return Transaction.builder()
                .reference(reference)
                .account(account)
                .bookedOn(LocalDate.parse(date))
                .original(new Money(new BigDecimal(amount), Currency.getInstance("KZT")))
                .amountKzt(new BigDecimal(amount))
                .merchant(merchant)
                .category(category)
                .build();
    }

    public static Transaction income(Account account, String reference, String date, String payer, String amount) {
        return Transaction.builder()
                .reference(reference)
                .account(account)
                .bookedOn(LocalDate.parse(date))
                .flow(Flow.INCOME)
                .original(new Money(new BigDecimal(amount), Currency.getInstance("KZT")))
                .amountKzt(new BigDecimal(amount))
                .merchant(payer)
                .category(Category.INCOME)
                .build();
    }

    /** A USD payment whose tenge value is given explicitly, so tests do not depend on the rate file. */
    public static Transaction usd(String reference, String date, String merchant, String usdAmount, String kztAmount) {
        return Transaction.builder()
                .reference(reference)
                .account(ACCOUNT)
                .bookedOn(LocalDate.parse(date))
                .original(new Money(new BigDecimal(usdAmount), Currency.getInstance("USD")))
                .amountKzt(new BigDecimal(kztAmount))
                .merchant(merchant)
                .category(Category.OTHER)
                .build();
    }
}
