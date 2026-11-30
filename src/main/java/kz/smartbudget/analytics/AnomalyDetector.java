package kz.smartbudget.analytics;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import kz.smartbudget.model.Transaction;

/** Runs every rule and merges findings so a transaction flagged twice shows once with both reasons. */
public final class AnomalyDetector {

    private final List<AnomalyRule> rules;

    public AnomalyDetector(List<AnomalyRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public List<FlaggedTransaction> detectAnomalies(List<Transaction> transactions) {
        List<Transaction> expenses = transactions.stream().filter(Transaction::isExpense).toList();
        return rules.stream()
                .flatMap(rule -> rule.findAnomalies(expenses).stream())
                .collect(Collectors.groupingBy(
                        anomaly -> anomaly.transaction().reference(),
                        LinkedHashMap::new,
                        Collectors.toList()))
                .values().stream()
                .map(findings -> new FlaggedTransaction(
                        findings.get(0).transaction(),
                        findings.stream().map(Anomaly::reason).distinct().toList()))
                .sorted(Comparator.comparing((FlaggedTransaction flagged) -> flagged.transaction().amountKzt())
                        .reversed()
                        .thenComparing(flagged -> flagged.transaction().reference()))
                .toList();
    }
}
