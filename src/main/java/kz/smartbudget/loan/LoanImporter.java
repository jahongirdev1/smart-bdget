package kz.smartbudget.loan;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import kz.smartbudget.spreadsheet.ImportPage;
import kz.smartbudget.spreadsheet.ImportReport;
import kz.smartbudget.spreadsheet.RowSorter;
import kz.smartbudget.spreadsheet.Xlsx;
import org.springframework.stereotype.Service;

@Service
public class LoanImporter {

    public static final ImportPage PAGE = new ImportPage("loan.import.title", "loans", "/loans",
            "loan.back", "/loans/import", "/loans/import/template.xlsx",
            List.of(new ImportPage.Column("A", "loan.field.lender", "client.import.required"),
                    new ImportPage.Column("B", "loan.field.principal", "client.import.required"),
                    new ImportPage.Column("C", "loan.field.rate", "loan.import.rateHint"),
                    new ImportPage.Column("D", "loan.field.term", "client.import.required"),
                    new ImportPage.Column("E", "loan.field.issuedOn", "debt.import.dateHint"),
                    new ImportPage.Column("F", "loan.field.keyword", "loan.import.keywordHint"),
                    new ImportPage.Column("G", "client.field.note", null)),
            "loan.import.rules", "loan.import.error.");

    private final LoanRepository loanRepository;
    private final RowSorter rowSorter;

    public LoanImporter(LoanRepository loanRepository, RowSorter rowSorter) {
        this.loanRepository = loanRepository;
        this.rowSorter = rowSorter;
    }

    /** A blank keyword falls back to the bank name; a repeat has a known bank, amount and issue date. */
    public ImportReport importLoans(InputStream xlsx) throws IOException {
        List<RowSorter.Candidate<LoanForm>> candidates = Xlsx.readDataRows(xlsx).stream().map(row -> {
            String lender = Xlsx.text(row.cells(), 0);
            String keyword = Xlsx.text(row.cells(), 5);
            return new RowSorter.Candidate<>(row.lineNumber(), new LoanForm(lender, Xlsx.amount(row.cells(), 1),
                    Xlsx.amount(row.cells(), 2), Xlsx.wholeNumber(row.cells(), 3, null), Xlsx.date(row.cells(), 4),
                    keyword.isEmpty() ? lender : keyword, Xlsx.text(row.cells(), 6)));
        }).toList();
        RowSorter.Sorted<LoanForm> sorted = rowSorter.sortRows(candidates,
                loanRepository.findLoans().stream()
                        .map(loan -> identityOf(loan.lender(), loan.principalKzt(), loan.issuedOn()))
                        .collect(Collectors.toSet()),
                form -> identityOf(form.lender(), form.principalKzt(), form.issuedOn()));
        loanRepository.insertLoans(sorted.accepted());
        return sorted.report();
    }

    private static String identityOf(String lender, BigDecimal principalKzt, LocalDate issuedOn) {
        return lender.strip().toLowerCase(Locale.ROOT) + "|" + principalKzt.stripTrailingZeros().toPlainString()
                + "|" + issuedOn;
    }
}
