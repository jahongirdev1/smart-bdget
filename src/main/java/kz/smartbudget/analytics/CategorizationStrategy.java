package kz.smartbudget.analytics;

import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;

public interface CategorizationStrategy {

    /** Returns {@link Category#UNCATEGORIZED} when this strategy has no opinion. */
    Category categorize(Transaction transaction);
}
