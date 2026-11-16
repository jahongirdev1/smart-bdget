package kz.smartbudget.ingest;

/** Control flow inside {@link RowCleaner}: carries why a row is dropped; no stack trace, thousands may be thrown. */
final class RowRejectedException extends RuntimeException {

    private final transient RejectionReason reason;

    RowRejectedException(RejectionReason reason) {
        super(reason.name(), null, false, false);
        this.reason = reason;
    }

    RejectionReason reason() {
        return reason;
    }
}
