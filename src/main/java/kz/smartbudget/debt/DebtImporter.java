package kz.smartbudget.debt;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kz.smartbudget.client.Client;
import kz.smartbudget.client.ClientRepository;
import kz.smartbudget.spreadsheet.ImportPage;
import kz.smartbudget.spreadsheet.ImportReport;
import kz.smartbudget.spreadsheet.RowSorter;
import kz.smartbudget.spreadsheet.Xlsx;
import org.springframework.stereotype.Service;

@Service
public class DebtImporter {

    public static final ImportPage PAGE = new ImportPage("debt.import.title", "debts", "/debts",
            "debt.back", "/debts/import", "/debts/import/template.xlsx",
            List.of(new ImportPage.Column("A", "debt.col.client", "debt.import.clientHint"),
                    new ImportPage.Column("B", "debt.field.total", "client.import.required"),
                    new ImportPage.Column("C", "debt.field.issuedOn", "debt.import.dateHint"),
                    new ImportPage.Column("D", "debt.field.firstDueOn", "debt.import.dateHint"),
                    new ImportPage.Column("E", "debt.field.installments", "debt.import.installmentsHint"),
                    new ImportPage.Column("F", "client.field.note", null)),
            "debt.import.rules", "debt.import.error.");

    private static final Pattern IIN_BIN = Pattern.compile("\\d{12}");

    private final DebtRepository debtRepository;
    private final ClientRepository clientRepository;
    private final RowSorter rowSorter;

    public DebtImporter(DebtRepository debtRepository, ClientRepository clientRepository, RowSorter rowSorter) {
        this.debtRepository = debtRepository;
        this.clientRepository = clientRepository;
        this.rowSorter = rowSorter;
    }

    /** A repeat has the same client, amount, dates and number of parts as a known debt. */
    public ImportReport importDebts(InputStream xlsx) throws IOException {
        List<Client> clients = clientRepository.findClients("");
        List<RowSorter.Candidate<DebtForm>> candidates = Xlsx.readDataRows(xlsx).stream().map(row -> {
            List<Client> matches = findClients(clients, Xlsx.iinBin(row.cells(), 0));
            DebtForm form = new DebtForm(matches.isEmpty() ? null : matches.get(0).id(),
                    Xlsx.amount(row.cells(), 1), Xlsx.date(row.cells(), 2), Xlsx.date(row.cells(), 3),
                    Xlsx.wholeNumber(row.cells(), 4, 1), Xlsx.text(row.cells(), 5));
            return new RowSorter.Candidate<>(row.lineNumber(), form,
                    matches.size() > 1 ? Set.of("clientAmbiguous") : Set.<String>of());
        }).toList();
        RowSorter.Sorted<DebtForm> sorted = rowSorter.sortRows(candidates,
                debtRepository.findReceivables().stream().map(DebtRepository.ReceivableWithPaid::receivable)
                        .map(debt -> identityOf(debt.clientId(), debt.totalKzt(), debt.issuedOn().toString(),
                                debt.firstDueOn().toString(), debt.installments()))
                        .collect(Collectors.toSet()),
                form -> identityOf(form.clientId(), form.totalKzt(), form.issuedOn().toString(),
                        form.firstDueOn().toString(), form.installments()));
        debtRepository.insertReceivables(sorted.accepted());
        return sorted.report();
    }

    /** By IIN/BIN when the cell holds twelve digits, otherwise by the exact name in any case. */
    private static List<Client> findClients(List<Client> clients, String reference) {
        if (IIN_BIN.matcher(reference).matches()) {
            return clients.stream().filter(client -> reference.equals(client.iinBin())).toList();
        }
        String name = reference.strip().toLowerCase(Locale.ROOT);
        return clients.stream().filter(client -> client.name().strip().toLowerCase(Locale.ROOT).equals(name))
                .toList();
    }

    private static String identityOf(Long clientId, BigDecimal totalKzt, String issuedOn,
                                     String firstDueOn, Integer installments) {
        return clientId + "|" + totalKzt.stripTrailingZeros().toPlainString() + "|" + issuedOn + "|" + firstDueOn
                + "|" + installments;
    }
}
