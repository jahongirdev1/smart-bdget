package kz.smartbudget.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;

/** Aggregations over statement rows; no for/while loops, every total is a Stream reduction. */
public final class SpendingAggregator {

    private static final int TOP_MERCHANT_LIMIT = 10;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Spending only: income rows are left out of every total. */
    public DashboardSummary summarize(List<Transaction> statementRows) {
        List<Transaction> transactions = statementRows.stream().filter(Transaction::isExpense).toList();
        BigDecimal total = totalKzt(transactions);
        SortedMap<YearMonth, BigDecimal> monthly = totalByMonth(transactions);
        BigDecimal averagePerMonth = monthly.isEmpty()
                ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(monthly.size()), 2, RoundingMode.HALF_UP);
        return new DashboardSummary(total, transactions.size(), averagePerMonth, monthly,
                shareByCategory(transactions, total), topMerchants(transactions, TOP_MERCHANT_LIMIT));
    }

    public BigDecimal totalKzt(List<Transaction> transactions) {
        return transactions.stream().map(Transaction::amountKzt).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public SortedMap<YearMonth, BigDecimal> totalByMonth(List<Transaction> transactions) {
        return transactions.stream().collect(Collectors.groupingBy(
                transaction -> YearMonth.from(transaction.bookedOn()),
                TreeMap::new,
                Collectors.reducing(BigDecimal.ZERO, Transaction::amountKzt, BigDecimal::add)));
    }

    public Map<Category, BigDecimal> totalByCategory(List<Transaction> transactions) {
        return transactions.stream()
                .collect(Collectors.groupingBy(
                        Transaction::category,
                        Collectors.reducing(BigDecimal.ZERO, Transaction::amountKzt, BigDecimal::add)))
                .entrySet().stream()
                .sorted(Map.Entry.<Category, BigDecimal>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (first, second) -> first, LinkedHashMap::new));
    }

    public List<MerchantTotal> topMerchants(List<Transaction> transactions, int limit) {
        return transactions.stream()
                .collect(Collectors.groupingBy(transaction -> MerchantNames.keyOf(transaction.merchant())))
                .values().stream()
                .map(group -> new MerchantTotal(
                        group.get(0).merchant(),
                        totalKzt(group),
                        group.size()))
                .sorted(Comparator.comparing(MerchantTotal::totalKzt).reversed())
                .limit(limit)
                .toList();
    }

    private List<CategoryShare> shareByCategory(List<Transaction> transactions, BigDecimal total) {
        Function<BigDecimal, BigDecimal> toPercent = amount -> total.signum() == 0
                ? BigDecimal.ZERO
                : amount.multiply(HUNDRED).divide(total, 1, RoundingMode.HALF_UP);
        return totalByCategory(transactions).entrySet().stream()
                .map(entry -> new CategoryShare(entry.getKey(), entry.getValue(), toPercent.apply(entry.getValue())))
                .toList();
    }
}
