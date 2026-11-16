package kz.smartbudget.ingest;

import java.util.List;
import java.util.Map;

public record ImportResult(
        long batchId,
        String fileName,
        int totalRows,
        int acceptedRows,
        Map<RejectionReason, Integer> rejectedByReason,
        List<RejectedRow> rejectedSample) {

    public int rejectedRows() {
        return totalRows - acceptedRows;
    }
}
