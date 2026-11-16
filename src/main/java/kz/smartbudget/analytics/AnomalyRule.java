package kz.smartbudget.analytics;

import java.util.List;
import kz.smartbudget.model.Transaction;

public interface AnomalyRule {

    List<Anomaly> findAnomalies(List<Transaction> transactions);
}
