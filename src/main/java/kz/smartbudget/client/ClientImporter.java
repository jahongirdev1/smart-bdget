package kz.smartbudget.client;

import jakarta.validation.Validator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Adds spreadsheet rows as clients with the rules of the manual form; invalid rows and repeats are left out. */
@Service
public class ClientImporter {

    /** {@code invalidFields} uses the {@link ClientForm} component names. */
    public record RejectedRow(int lineNumber, Set<String> invalidFields) {
    }

    public record ImportReport(int added, List<Integer> duplicateLines, List<RejectedRow> rejected) {
    }

    private final ClientRepository clientRepository;
    private final Validator validator;
    private final Clock clock;

    public ClientImporter(ClientRepository clientRepository, Validator validator, Clock clock) {
        this.clientRepository = clientRepository;
        this.validator = validator;
        this.clock = clock;
    }

    /** A repeat is an IIN/BIN already known, or, without one, a known name and phone; within the file too. */
    public ImportReport importClients(List<ClientSpreadsheet.SheetRow> rows) {
        Set<String> knownKeys = clientRepository.findClients("").stream()
                .map(client -> identityOf(client.name(), client.phone(), client.iinBin()))
                .collect(Collectors.toCollection(HashSet::new));
        List<ClientForm> accepted = new ArrayList<>();
        List<Integer> duplicates = new ArrayList<>();
        List<RejectedRow> rejected = new ArrayList<>();
        for (ClientSpreadsheet.SheetRow row : rows) {
            Set<String> invalid = validator.validate(row.form()).stream()
                    .map(violation -> violation.getPropertyPath().toString()).collect(Collectors.toSet());
            if (!invalid.isEmpty()) {
                rejected.add(new RejectedRow(row.lineNumber(), invalid));
            } else if (!knownKeys.add(identityOf(row.form().name(), row.form().phone(), row.form().iinBin()))) {
                duplicates.add(row.lineNumber());
            } else {
                accepted.add(row.form());
            }
        }
        clientRepository.insertClients(accepted, LocalDate.now(clock));
        return new ImportReport(accepted.size(), duplicates, rejected);
    }

    private static String identityOf(String name, String phone, String iinBin) {
        if (iinBin != null && !iinBin.isBlank()) {
            return "iin:" + iinBin.strip();
        }
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        return "name:" + name.strip().toLowerCase(Locale.ROOT) + "|" + digits;
    }
}
