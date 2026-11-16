package kz.smartbudget.ingest;

import kz.smartbudget.model.Transaction;

public sealed interface RowOutcome {

    record Accepted(RawRow row, Transaction transaction) implements RowOutcome {
    }

    record Rejected(RawRow row, RejectionReason reason) implements RowOutcome {
    }
}
