package kz.smartbudget.ingest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ParallelCleanerTest {

    private static final String IBAN = "KZ86125KZT5004100100";
    private final ParallelCleaner cleaner = new ParallelCleaner(new RowCleaner(
            new ExchangeRates(Map.of("KZT", BigDecimal.ONE))));

    private static RawRow row(int lineNumber, String reference) {
        return new RawRow(lineNumber, reference,
                List.of(reference, "2026-01-02", IBAN, "-5", "KZT", "Magnum"));
    }

    @Test
    void keepsFileOrderAcrossChunkBoundaries() {
        List<RawRow> rows = IntStream.rangeClosed(1, 1200).mapToObj(line -> row(line, "R" + line)).toList();

        CleaningResult result = cleaner.cleanAll(rows, List.of());

        assertEquals(1200, result.accepted().size());
        assertEquals("R1", result.accepted().get(0).reference());
        assertEquals("R501", result.accepted().get(500).reference());
        assertEquals("R1200", result.accepted().get(1199).reference());
    }

    @Test
    void firstCopyOfReferenceWinsEvenWhenCopiesAreInDifferentChunks() {
        List<RawRow> rows = new ArrayList<>(IntStream.rangeClosed(1, 700).mapToObj(line -> row(line, "R" + line)).toList());
        rows.add(row(701, "R3"));

        CleaningResult result = cleaner.cleanAll(rows, List.of());

        assertEquals(700, result.accepted().size());
        assertEquals(List.of(new RejectedRow(701, "R3", RejectionReason.DUPLICATE_REFERENCE)), result.rejected());
    }

    @Test
    void reportsProgressOncePerChunk() {
        List<RawRow> rows = IntStream.rangeClosed(1, 1200).mapToObj(line -> row(line, "R" + line)).toList();
        List<Integer> progress = new ArrayList<>();
        ImportListener listener = new ImportListener() {
            @Override
            public void onChunkCleaned(int rowsDone, int rowsTotal) {
                progress.add(rowsDone);
            }
        };

        cleaner.cleanAll(rows, List.of(listener));

        assertEquals(List.of(500, 1000, 1200), progress);
    }
}
