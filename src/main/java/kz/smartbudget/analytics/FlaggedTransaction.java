package kz.smartbudget.analytics;

import java.util.List;
import kz.smartbudget.model.Transaction;

public record FlaggedTransaction(Transaction transaction, List<AnomalyReason> reasons) {
}
