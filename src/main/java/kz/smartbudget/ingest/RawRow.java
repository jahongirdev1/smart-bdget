package kz.smartbudget.ingest;

import java.util.List;

/** One statement row before cleaning; {@code lineNumber} is the file line (CSV) or element position (JSON). */
public record RawRow(int lineNumber, String rawText, List<String> fields) {
}
