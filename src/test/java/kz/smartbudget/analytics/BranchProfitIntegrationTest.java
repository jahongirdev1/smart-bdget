package kz.smartbudget.analytics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;
import kz.smartbudget.ingest.ImportResult;
import kz.smartbudget.ingest.ImportService;
import kz.smartbudget.model.Category;
import kz.smartbudget.repo.TransactionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The branch report over the generated business statement matches the totals the generator wrote down. */
@SpringBootTest
class BranchProfitIntegrationTest {

    @Autowired
    private ImportService importService;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private ProfitCalculator profitCalculator;

    @AfterEach
    void cleanDatabase() {
        importService.deleteAllImports();
    }

    private static String resource(String path) throws Exception {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void everyBranchHasTheIncomeExpensesAndTaxesThatWerePlanted() throws Exception {
        JsonNode truth = JsonMapper.builder().build().readTree(resource("datasets/dataset-truth.json"))
                .get("business.csv");
        ImportResult imported = importService.importStatement("business.csv", resource("datasets/business.csv"));

        Map<String, ProfitAndLoss> byIban = profitCalculator.summarizeByBranch(transactionRepository.findAll())
                .entrySet().stream().collect(Collectors.toMap(entry -> entry.getKey().iban().value(),
                        Map.Entry::getValue));

        assertEquals(truth.get("expectedAccepted").asInt(), imported.acceptedRows());
        assertEquals(truth.get("branches").propertyNames().stream().collect(Collectors.toSet()), byIban.keySet());
        truth.get("branches").properties().forEach(branch -> {
            ProfitAndLoss actual = byIban.get(branch.getKey());
            assertEquals(new BigDecimal(branch.getValue().get("incomeKzt").asString()), actual.incomeKzt());
            assertEquals(new BigDecimal(branch.getValue().get("expensesKzt").asString()), actual.expensesKzt());
            assertEquals(new BigDecimal(branch.getValue().get("taxesKzt").asString()), actual.taxesKzt());
        });
    }

    @Test
    void everyTaxPaymentIsCategorisedAsTaxDespiteMerchantNoise() throws Exception {
        importService.importStatement("business.csv", resource("datasets/business.csv"));

        long taxPayments = transactionRepository.findAll().stream()
                .filter(transaction -> transaction.category() == Category.TAXES).count();

        assertEquals(66, taxPayments, "3 branches x 11 paid months x 2 tax payments");
    }
}
