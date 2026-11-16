package kz.smartbudget.ingest;

public enum RejectionReason {
    EMPTY_ROW,
    REPEATED_HEADER,
    WRONG_COLUMNS,
    MISSING_REFERENCE,
    BAD_DATE,
    BAD_ACCOUNT,
    BAD_AMOUNT,
    BAD_CURRENCY,
    MISSING_MERCHANT,
    DUPLICATE_REFERENCE
}
