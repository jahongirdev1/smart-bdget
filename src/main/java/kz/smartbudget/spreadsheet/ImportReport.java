package kz.smartbudget.spreadsheet;

import java.util.List;
import java.util.Set;

/** What an import did, by Excel row number; {@code invalidFields} are the names of the importing form's fields. */
public record ImportReport(int added, List<Integer> duplicateLines, List<RejectedRow> rejected) {

    public record RejectedRow(int lineNumber, Set<String> invalidFields) {
    }
}
