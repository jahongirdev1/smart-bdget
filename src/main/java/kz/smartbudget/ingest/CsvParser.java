package kz.smartbudget.ingest;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Reads quoted CSV (RFC 4180 quotes, comma separator, one record per line); the first line is the header. */
public final class CsvParser implements TransactionParser {

    private static final char BYTE_ORDER_MARK = '﻿';

    @Override
    public List<RawRow> parseRows(String content) {
        List<String> lines = content.replace(String.valueOf(BYTE_ORDER_MARK), "").lines().toList();
        return IntStream.range(1, lines.size())
                .mapToObj(index -> new RawRow(index + 1, lines.get(index), splitLine(lines.get(index))))
                .toList();
    }

    static List<String> splitLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean insideQuotes = false;
        for (int position = 0; position < line.length(); position++) {
            char symbol = line.charAt(position);
            if (insideQuotes && symbol == '"' && position + 1 < line.length() && line.charAt(position + 1) == '"') {
                current.append('"');
                position++;
            } else if (symbol == '"') {
                insideQuotes = !insideQuotes;
            } else if (symbol == ',' && !insideQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(symbol);
            }
        }
        if (!line.isEmpty()) {
            fields.add(current.toString());
        }
        return fields;
    }
}
