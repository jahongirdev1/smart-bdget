package kz.smartbudget.ingest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import kz.smartbudget.model.Transaction;
import org.springframework.stereotype.Component;

/** Cleans chunks on virtual threads, then merges them in file order so the first copy of a reference wins. */
@Component
public class ParallelCleaner {

    private static final int CHUNK_SIZE = 500;

    private final RowCleaner rowCleaner;

    public ParallelCleaner(RowCleaner rowCleaner) {
        this.rowCleaner = rowCleaner;
    }

    public CleaningResult cleanAll(List<RawRow> rows, List<ImportListener> listeners) {
        List<List<RawRow>> chunks = splitIntoChunks(rows);
        List<Transaction> accepted = new ArrayList<>();
        List<RejectedRow> rejected = new ArrayList<>();
        Set<String> seenReferences = new HashSet<>();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<List<RowOutcome>>> pending = chunks.stream()
                    .map(chunk -> executor.submit(() -> chunk.stream().map(rowCleaner::clean).toList()))
                    .toList();
            int rowsDone = 0;
            for (int index = 0; index < pending.size(); index++) {
                mergeInOrder(awaitChunk(pending.get(index)), seenReferences, accepted, rejected);
                rowsDone += chunks.get(index).size();
                int rowsCleaned = rowsDone;
                listeners.forEach(listener -> listener.onChunkCleaned(rowsCleaned, rows.size()));
            }
        }
        return new CleaningResult(rows.size(), accepted, rejected);
    }

    private static List<List<RawRow>> splitIntoChunks(List<RawRow> rows) {
        int chunkCount = (rows.size() + CHUNK_SIZE - 1) / CHUNK_SIZE;
        return IntStream.range(0, chunkCount)
                .mapToObj(chunk -> rows.subList(chunk * CHUNK_SIZE, Math.min(rows.size(), (chunk + 1) * CHUNK_SIZE)))
                .toList();
    }

    private static void mergeInOrder(List<RowOutcome> outcomes, Set<String> seenReferences,
                                     List<Transaction> accepted, List<RejectedRow> rejected) {
        for (RowOutcome outcome : outcomes) {
            switch (outcome) {
                case RowOutcome.Accepted success -> {
                    if (seenReferences.add(success.transaction().reference())) {
                        accepted.add(success.transaction());
                    } else {
                        rejected.add(RejectedRow.of(success.row(), RejectionReason.DUPLICATE_REFERENCE));
                    }
                }
                case RowOutcome.Rejected failure -> rejected.add(RejectedRow.of(failure.row(), failure.reason()));
            }
        }
    }

    private static List<RowOutcome> awaitChunk(Future<List<RowOutcome>> chunk) {
        try {
            return chunk.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Import interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Cleaning failed", e.getCause());
        }
    }
}
