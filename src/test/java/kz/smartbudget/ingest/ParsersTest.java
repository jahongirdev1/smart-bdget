package kz.smartbudget.ingest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class ParsersTest {

    @Test
    void csvSkipsHeaderAndKeepsFileLineNumbers() {
        String content = "reference,date,account,amount,currency,merchant\nR1,2026-01-02,ACC,-5,KZT,Magnum\n";

        List<RawRow> rows = new CsvParser().parseRows(content);

        assertEquals(1, rows.size());
        assertEquals(2, rows.get(0).lineNumber());
        assertEquals(List.of("R1", "2026-01-02", "ACC", "-5", "KZT", "Magnum"), rows.get(0).fields());
    }

    @Test
    void csvReadsQuotedCommasAndEscapedQuotes() {
        assertEquals(List.of("a", "-2 840,00", "say \"hi\"", ""), CsvParser.splitLine("a,\"-2 840,00\",\"say \"\"hi\"\"\","));
    }

    @Test
    void csvBlankLineBecomesRowWithoutFields() {
        List<RawRow> rows = new CsvParser().parseRows("h\n\nR1,x\n");

        assertEquals(List.of(), rows.get(0).fields());
        assertEquals(3, rows.get(1).lineNumber());
    }

    @Test
    void jsonReadsNumbersStringsAndNulls() {
        String content = "[{\"reference\":\"R1\",\"date\":\"2026-01-02\",\"account\":\"ACC\","
                + "\"amount\":33730.00,\"currency\":\"KZT\",\"merchant\":null}, {}, 7]";

        List<RawRow> rows = new JsonParser().parseRows(content);

        assertEquals(List.of("R1", "2026-01-02", "ACC", "33730.00", "KZT", ""), rows.get(0).fields());
        assertEquals(List.of("", "", "", "", "", ""), rows.get(1).fields());
        assertEquals(List.of("7"), rows.get(2).fields());
        assertEquals(3, rows.get(2).lineNumber());
    }

    @Test
    void jsonRejectsMalformedAndNonArrayInput() {
        assertThrows(IllegalArgumentException.class, () -> new JsonParser().parseRows("[{\"a\":"));
        assertThrows(IllegalArgumentException.class, () -> new JsonParser().parseRows("{\"a\":1}"));
    }

    @Test
    void factoryPicksParserByExtensionCaseInsensitively() {
        ParserFactory factory = new ParserFactory();

        assertEquals(CsvParser.class, factory.createFor("May.CSV").getClass());
        assertEquals(JsonParser.class, factory.createFor("may.json").getClass());
        assertThrows(IllegalArgumentException.class, () -> factory.createFor("may.xlsx"));
    }
}
