package kz.smartbudget.analytics;

import java.util.List;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;

/** Asks strategies in order; the first one that does not answer UNCATEGORIZED decides. */
public final class Categorizer {

    private final List<CategorizationStrategy> strategies;

    public Categorizer(List<CategorizationStrategy> strategies) {
        this.strategies = List.copyOf(strategies);
    }

    public Category categorize(Transaction transaction) {
        return strategies.stream()
                .map(strategy -> strategy.categorize(transaction))
                .filter(category -> category != Category.UNCATEGORIZED)
                .findFirst()
                .orElse(Category.UNCATEGORIZED);
    }

    public List<Transaction> categorizeAll(List<Transaction> transactions) {
        return transactions.stream()
                .map(transaction -> transaction.withCategory(categorize(transaction)))
                .toList();
    }
}
