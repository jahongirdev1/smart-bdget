package kz.smartbudget.analytics;

import kz.smartbudget.model.Transaction;

public record Anomaly(Transaction transaction, AnomalyReason reason) {
}
