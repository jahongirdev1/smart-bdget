package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Iban;
import kz.smartbudget.model.Money;
import kz.smartbudget.model.Transaction;

final class TestTransactions {

    static final Account ACCOUNT = new Account(new Iban("KZ86125KZT5004100100"), "Main card");

    private TestTransactions() {
    }

    static Transaction kzt(String reference, String date, String merchant, Category category, String amount) {
        return Transaction.builder()
                .reference(reference)
                .account(ACCOUNT)
                .bookedOn(LocalDate.parse(date))
                .original(new Money(new BigDecimal(amount), Currency.getInstance("KZT")))
                .amountKzt(new BigDecimal(amount))
                .merchant(merchant)
                .category(category)
                .build();
    }
}
