package kz.smartbudget.analytics;

import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;

public final class OtherFallbackStrategy implements CategorizationStrategy {

    @Override
    public Category categorize(Transaction transaction) {
        return Category.OTHER;
    }
}
