package kz.smartbudget.spreadsheet;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.ui.Model;
import org.springframework.web.multipart.MultipartFile;

/**
 * What the shared import page shows for one kind of record. Keys are message keys; a rejected field {@code f}
 * is explained by {@code errorKeyPrefix + f}.
 */
public record ImportPage(String titleKey, String nav, String listUrl, String backKey, String actionUrl,
                         String templateUrl, List<Column> columns, String rulesKey, String errorKeyPrefix) {

    /** {@code noteKey} is null for a column without a remark. */
    public record Column(String letter, String labelKey, String noteKey) {
    }

    @FunctionalInterface
    public interface SheetImport {
        ImportReport importFrom(InputStream xlsx) throws IOException;
    }

    private static final String VIEW = "spreadsheet-import";

    public String show(Model model) {
        model.addAttribute("page", this);
        return VIEW;
    }

    /** Runs the import and shows its report, or a hint when the upload is empty or not an .xlsx file. */
    public String importUpload(MultipartFile file, SheetImport sheetImport, Model model) {
        if (file.isEmpty()) {
            model.addAttribute("errorKey", "import.error.empty");
            return show(model);
        }
        try (InputStream xlsx = file.getInputStream()) {
            model.addAttribute("report", sheetImport.importFrom(xlsx));
        } catch (IOException unreadable) {
            model.addAttribute("errorKey", "client.import.error.format");
        }
        return show(model);
    }

    /** An empty .xlsx whose header row names the columns in the reader's language. */
    public void writeTemplate(HttpServletResponse response, MessageSource messages, Locale locale)
            throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"template.xlsx\"");
        Xlsx.writeTemplate(response.getOutputStream(), "Data", columns.stream()
                .map(column -> messages.getMessage(column.labelKey(), null, locale)).toList());
    }
}
