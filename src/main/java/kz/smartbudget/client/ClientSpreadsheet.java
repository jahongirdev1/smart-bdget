package kz.smartbudget.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;
import org.dhatim.fastexcel.reader.ExcelReaderException;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;

/** The .xlsx layout for clients: row 1 is a header, then name, phone, IIN/BIN and note in columns A to D. */
public final class ClientSpreadsheet {

    /** {@code lineNumber} is the Excel row number the user sees. */
    public record SheetRow(int lineNumber, ClientForm form) {
    }

    private static final int NAME = 0;
    private static final int PHONE = 1;
    private static final int IIN_BIN = 2;
    private static final int NOTE = 3;
    private static final int IIN_BIN_DIGITS = 12;
    private static final Pattern SHORT_DIGITS = Pattern.compile("\\d{1,11}");

    private ClientSpreadsheet() {
    }

    /** Reads the first sheet; rows with all four cells blank are skipped. */
    public static List<SheetRow> readClients(InputStream xlsx) throws IOException {
        try (ReadableWorkbook workbook = new ReadableWorkbook(xlsx)) {
            return workbook.getFirstSheet().read().stream()
                    .filter(row -> row.getRowNum() > 1)
                    .map(row -> new SheetRow(row.getRowNum(), new ClientForm(text(row, NAME), text(row, PHONE),
                            iinBin(row), text(row, NOTE))))
                    .filter(row -> !isBlank(row.form()))
                    .toList();
        } catch (ExcelReaderException notXlsx) {
            throw new IOException("Not a readable .xlsx file", notXlsx);
        }
    }

    public static void writeTemplate(OutputStream out, List<String> headers) throws IOException {
        Workbook workbook = new Workbook(out, "SmartBudget-KZ", "1.0");
        Worksheet sheet = workbook.newWorksheet("Clients");
        for (int column = 0; column < headers.size(); column++) {
            sheet.value(0, column, headers.get(column));
            sheet.style(0, column).bold().fillColor("E2DED4").set();
            sheet.width(column, column == NOTE ? 40 : 24);
        }
        workbook.finish();
    }

    /** Numbers come back without Excel's decimal tail, so a phone typed as a number stays all digits. */
    private static String text(Row row, int column) {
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

    /** An IIN typed as a number loses its leading zeros in Excel (born in the 2000s: 05…); they are put back. */
    private static String iinBin(Row row) {
        String value = text(row, IIN_BIN);
        boolean typedAsNumber = row.getOptionalCell(IIN_BIN).map(cell -> cell.getType() == CellType.NUMBER)
                .orElse(false);
        return typedAsNumber && SHORT_DIGITS.matcher(value).matches()
                ? "0".repeat(IIN_BIN_DIGITS - value.length()) + value : value;
    }

    private static boolean isBlank(ClientForm form) {
        return form.name().isBlank() && form.phone().isBlank() && form.iinBin().isBlank() && form.note().isBlank();
    }
}
