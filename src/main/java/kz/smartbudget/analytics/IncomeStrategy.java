package kz.smartbudget.analytics;

import kz.smartbudget.model.Category;
import kz.smartbudget.model.Flow;
import kz.smartbudget.model.Transaction;

public final class IncomeStrategy implements CategorizationStrategy {

    @Override
    public Category categorize(Transaction transaction) {
        return transaction.flow() == Flow.INCOME ? Category.INCOME : Category.UNCATEGORIZED;
    }
}
