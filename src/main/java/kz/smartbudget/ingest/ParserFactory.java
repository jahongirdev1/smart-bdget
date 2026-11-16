package kz.smartbudget.ingest;

import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class ParserFactory {

    public TransactionParser createFor(String fileName) {
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".csv")) {
            return new CsvParser();
        }
        if (lowerName.endsWith(".json")) {
            return new JsonParser();
        }
        throw new IllegalArgumentException("Unsupported statement format: " + fileName);
    }
}
