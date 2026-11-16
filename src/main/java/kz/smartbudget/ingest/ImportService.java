package kz.smartbudget.ingest;

import java.util.List;
import kz.smartbudget.analytics.Categorizer;
import kz.smartbudget.repo.ImportRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;

@Service
public class ImportService {

    private static final int REJECTED_SAMPLE_SIZE = 20;

    private final ParserFactory parserFactory;
    private final ParallelCleaner parallelCleaner;
    private final Categorizer categorizer;
    private final ImportRepository importRepository;
    private final List<ImportListener> listeners;

    public ImportService(ParserFactory parserFactory, ParallelCleaner parallelCleaner, Categorizer categorizer,
                         ImportRepository importRepository, List<ImportListener> listeners) {
        this.parserFactory = parserFactory;
        this.parallelCleaner = parallelCleaner;
        this.categorizer = categorizer;
        this.importRepository = importRepository;
        this.listeners = listeners;
    }

    public ImportResult importStatement(String fileName, String content) {
        long startedAt = System.nanoTime();
        List<RawRow> rows = parserFactory.createFor(fileName).parseRows(content);
        CleaningResult cleanedRows = parallelCleaner.cleanAll(rows, listeners);
        CleaningResult cleaned = cleanedRows.withAccepted(categorizer.categorizeAll(cleanedRows.accepted()));
        long batchId = importRepository.saveImport(fileName, cleaned);
        ImportResult result = new ImportResult(
                batchId,
                fileName,
                cleaned.totalRows(),
                cleaned.accepted().size(),
                cleaned.rejectedByReason(),
                cleaned.rejected().stream().limit(REJECTED_SAMPLE_SIZE).toList());
        long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;
        listeners.forEach(listener -> listener.onImportFinished(result, elapsedMillis));
        return result;
    }

    public void deleteAllImports() {
        importRepository.deleteAllImports();
    }

    @Configuration
    static class RatesConfiguration {

        @Bean
        ExchangeRates exchangeRates() {
            return ExchangeRates.loadFromClasspath();
        }
    }
}
