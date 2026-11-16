package kz.smartbudget.ingest;

public record RejectedRow(int lineNumber, String rawText, RejectionReason reason) {

    static RejectedRow of(RawRow row, RejectionReason reason) {
        return new RejectedRow(row.lineNumber(), row.rawText(), reason);
    }
}
