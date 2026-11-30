package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Flow;
import kz.smartbudget.model.Transaction;

/** Each account is one branch: its income, expenses, taxes and what is left. */
public final class ProfitCalculator {

    public ProfitAndLoss summarize(List<Transaction> transactions) {
        return new ProfitAndLoss(
                totalKzt(transactions, transaction -> transaction.flow() == Flow.INCOME),
                totalKzt(transactions, transaction -> transaction.isExpense()
                        && transaction.category() != Category.TAXES),
                totalKzt(transactions, transaction -> transaction.isExpense()
                        && transaction.category() == Category.TAXES));
    }

    /** Most profitable branch first. */
    public Map<Account, ProfitAndLoss> summarizeByBranch(List<Transaction> transactions) {
        return transactions.stream()
                .collect(Collectors.groupingBy(Transaction::account,
                        Collectors.collectingAndThen(Collectors.toList(), this::summarize)))
                .entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.comparing(ProfitAndLoss::profitKzt).reversed()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (first, second) -> first, LinkedHashMap::new));
    }

    public SortedMap<YearMonth, ProfitAndLoss> summarizeByMonth(List<Transaction> transactions) {
        return transactions.stream()
                .collect(Collectors.groupingBy(transaction -> YearMonth.from(transaction.bookedOn()), TreeMap::new,
                        Collectors.collectingAndThen(Collectors.toList(), this::summarize)));
    }

    private static BigDecimal totalKzt(List<Transaction> transactions, Predicate<Transaction> counted) {
        return transactions.stream().filter(counted).map(Transaction::amountKzt)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
