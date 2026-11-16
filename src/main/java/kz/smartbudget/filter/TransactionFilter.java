package kz.smartbudget.filter;

import java.util.List;
import java.util.function.Predicate;
import kz.smartbudget.model.Transaction;

/** Immutable, composable row filter: every combinator returns a new filter. */
public final class TransactionFilter {

    private static final TransactionFilter ALL = new TransactionFilter(transaction -> true);

    private final Predicate<Transaction> predicate;

    private TransactionFilter(Predicate<Transaction> predicate) {
        this.predicate = predicate;
    }

    public static TransactionFilter all() {
        return ALL;
    }

    public static TransactionFilter of(Predicate<Transaction> predicate) {
        return new TransactionFilter(predicate);
    }

    public TransactionFilter and(Predicate<Transaction> other) {
        return new TransactionFilter(predicate.and(other));
    }

    public TransactionFilter or(Predicate<Transaction> other) {
        return new TransactionFilter(predicate.or(other));
    }

    public TransactionFilter negate() {
        return new TransactionFilter(predicate.negate());
    }

    public boolean matches(Transaction transaction) {
        return predicate.test(transaction);
    }

    public List<Transaction> apply(List<Transaction> transactions) {
        return transactions.stream().filter(predicate).toList();
    }
}
