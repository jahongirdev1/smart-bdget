package kz.smartbudget.client;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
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
public class ClientImporter {

    public static final ImportPage PAGE = new ImportPage("client.import.title", "clients", "/clients",
            "client.import.back", "/clients/import", "/clients/import/template.xlsx",
            List.of(new ImportPage.Column("A", "client.field.name", "client.import.required"),
                    new ImportPage.Column("B", "client.field.phone", null),
                    new ImportPage.Column("C", "client.field.iinBin", "client.import.iinHint"),
                    new ImportPage.Column("D", "client.field.note", null)),
            "client.import.rules", "client.error.");

    private final ClientRepository clientRepository;
    private final RowSorter rowSorter;
    private final Clock clock;

    public ClientImporter(ClientRepository clientRepository, RowSorter rowSorter, Clock clock) {
        this.clientRepository = clientRepository;
        this.rowSorter = rowSorter;
        this.clock = clock;
    }

    /** A repeat is an IIN/BIN already known, or, without one, a known name and phone. */
    public ImportReport importClients(InputStream xlsx) throws IOException {
        List<RowSorter.Candidate<ClientForm>> candidates = Xlsx.readDataRows(xlsx).stream()
                .map(row -> new RowSorter.Candidate<>(row.lineNumber(), new ClientForm(
                        Xlsx.text(row.cells(), 0), Xlsx.text(row.cells(), 1), Xlsx.iinBin(row.cells(), 2),
                        Xlsx.text(row.cells(), 3))))
                .toList();
        RowSorter.Sorted<ClientForm> sorted = rowSorter.sortRows(candidates,
                clientRepository.findClients("").stream()
                        .map(client -> identityOf(client.name(), client.phone(), client.iinBin()))
                        .collect(Collectors.toSet()),
                form -> identityOf(form.name(), form.phone(), form.iinBin()));
        clientRepository.insertClients(sorted.accepted(), LocalDate.now(clock));
        return sorted.report();
    }

    private static String identityOf(String name, String phone, String iinBin) {
        if (iinBin != null && !iinBin.isBlank()) {
            return "iin:" + iinBin.strip();
        }
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        return "name:" + name.strip().toLowerCase(Locale.ROOT) + "|" + digits;
    }
}
