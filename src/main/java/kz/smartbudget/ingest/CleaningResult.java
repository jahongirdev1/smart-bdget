package kz.smartbudget.ingest;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kz.smartbudget.model.Transaction;

public record CleaningResult(int totalRows, List<Transaction> accepted, List<RejectedRow> rejected) {

    public CleaningResult withAccepted(List<Transaction> newAccepted) {
        return new CleaningResult(totalRows, newAccepted, rejected);
    }

    public Map<RejectionReason, Integer> rejectedByReason() {
        return rejected.stream().collect(Collectors.groupingBy(
                RejectedRow::reason,
                () -> new EnumMap<>(RejectionReason.class),
                Collectors.collectingAndThen(Collectors.counting(), Long::intValue)));
    }
}
