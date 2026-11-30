package kz.smartbudget.web;

import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Transaction;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Branch names come from {@code branches.json} (IBAN to name); an account missing there keeps its own label. */
@Component
public class BranchDirectory {

    public record Branch(String fingerprint, String name) {
    }

    private final Map<String, String> namesByIban;

    public BranchDirectory() {
        try (InputStream stream = new ClassPathResource("branches.json").getInputStream()) {
            namesByIban = Map.copyOf(JsonMapper.builder().build()
                    .readValue(stream, new TypeReference<Map<String, String>>() { }));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read branches.json", e);
        }
    }

    public Branch branchOf(Account account) {
        return new Branch(account.iban().fingerprint(),
                namesByIban.getOrDefault(account.iban().value(), account.ownerLabel()));
    }

    public List<Branch> listBranches(List<Transaction> transactions) {
        return transactions.stream().map(Transaction::account).distinct().map(this::branchOf)
                .sorted(Comparator.comparing(Branch::name)).toList();
    }
}
