package kz.smartbudget.spreadsheet;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import kz.smartbudget.model.DayFirstDates;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;
import org.dhatim.fastexcel.reader.ExcelReaderException;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;

/** Import sheets: the first sheet, row 1 a header, one record per row below it; cell readers return null for junk. */
public final class Xlsx {

    /** {@code lineNumber} is the Excel row number the user sees. */
    public record DataRow(int lineNumber, Row cells) {
    }

    private static final Pattern SPACES = Pattern.compile("[\\s\\u00A0\\u202F]+");
    private static final Pattern WHOLE_DIGITS = Pattern.compile("\\d+");

    private Xlsx() {
    }

    /** Rows with every cell blank are skipped, so trailing formatting or gaps add no records. */
    public static List<DataRow> readDataRows(InputStream xlsx) throws IOException {
        try (ReadableWorkbook workbook = new ReadableWorkbook(xlsx)) {
            return workbook.getFirstSheet().read().stream()
                    .filter(row -> row.getRowNum() > 1)
                    .filter(row -> row.stream().anyMatch(cell -> cell != null && !cell.getText().isBlank()))
                    .map(row -> new DataRow(row.getRowNum(), row))
                    .toList();
        } catch (ExcelReaderException notXlsx) {
            throw new IOException("Not a readable .xlsx file", notXlsx);
        }
    }

    /** Numbers come back without Excel's decimal tail, so a phone typed as a number stays all digits. */
    public static String text(Row row, int column) {
        Optional<Cell> cell = row.getOptionalCell(column);
        if (cell.isEmpty()) {
            return "";
        }
        if (cell.get().getType() == CellType.NUMBER) {
            BigDecimal number = cell.get().asNumber();
            return number.signum() == 0 ? "0" : number.stripTrailingZeros().toPlainString();
        }
        return cell.get().getText().strip();
    }

    /** Twelve digits for an IIN/BIN typed as a number, whose leading zeros Excel drops (born in the 2000s: 05…). */
    public static String iinBin(Row row, int column) {
        String value = text(row, column);
        boolean typedAsNumber = row.getOptionalCell(column).map(cell -> cell.getType() == CellType.NUMBER)
                .orElse(false);
        return typedAsNumber && WHOLE_DIGITS.matcher(value).matches() && value.length() < 12
                ? "0".repeat(12 - value.length()) + value : value;
    }

    /** A number cell, or text such as "1 200 000,50"; null when blank or not a number. */
    public static BigDecimal amount(Row row, int column) {
        String digits = SPACES.matcher(text(row, column)).replaceAll("").replace(',', '.');
        try {
            return digits.isEmpty() ? null : new BigDecimal(digits);
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    /** An Excel date (a number cell) or day-first text; null when blank or not a date. */
    public static LocalDate date(Row row, int column) {
        Optional<Cell> cell = row.getOptionalCell(column);
        if (cell.isPresent() && cell.get().getType() == CellType.NUMBER) {
            return cell.get().asDate().toLocalDate();
        }
        return DayFirstDates.parse(text(row, column)).orElse(null);
    }

    /** A whole number; {@code whenBlank} for an empty cell, null for anything else that is not whole. */
    public static Integer wholeNumber(Row row, int column, Integer whenBlank) {
        BigDecimal value = amount(row, column);
        if (value == null) {
            return text(row, column).isEmpty() ? whenBlank : null;
        }
        try {
            return value.intValueExact();
        } catch (ArithmeticException notWhole) {
            return null;
        }
    }

    public static void writeTemplate(OutputStream out, String sheetName, List<String> headers) throws IOException {
        Workbook workbook = new Workbook(out, "SmartBudget-KZ", "1.0");
        Worksheet sheet = workbook.newWorksheet(sheetName);
        for (int column = 0; column < headers.size(); column++) {
            sheet.value(0, column, headers.get(column));
            sheet.style(0, column).bold().fillColor("E2DED4").set();
            sheet.width(column, Math.max(16, headers.get(column).length() + 6));
        }
        workbook.finish();
    }
}
