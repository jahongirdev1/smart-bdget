package kz.smartbudget.analytics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import kz.smartbudget.ingest.ImportService;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;
import kz.smartbudget.repo.TransactionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Runs the detectors on the generated statement and compares with what the generator planted. */
@SpringBootTest
class DatasetDetectionIntegrationTest {

    private static final List<String> PLANTED_RECURRING = List.of(
            "Beeline", "Kazakhtelecom", "Yandex Plus", "Fitness Zone", "Netflix", "Apple iCloud", "Aqua Delivery");

    @Autowired
    private ImportService importService;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private RecurringDetector recurringDetector;

    @Autowired
    private AnomalyDetector anomalyDetector;

    private List<Transaction> stored;

    @BeforeEach
    void importCsv() throws Exception {
        String csv = new ClassPathResource("datasets/messy.csv").getContentAsString(StandardCharsets.UTF_8);
        importService.importStatement("messy.csv", csv);
        stored = transactionRepository.findAll();
    }

    @AfterEach
    void cleanDatabase() {
        importService.deleteAllImports();
    }

    @Test
    void findsEveryPlantedRecurringPaymentWithItsRhythm() {
        List<RecurringPayment> found = recurringDetector.detectRecurringPayments(stored);

        Set<String> foundKeys = found.stream().map(payment -> MerchantNames.keyOf(payment.merchant()))
                .collect(Collectors.toSet());
        assertTrue(foundKeys.containsAll(PLANTED_RECURRING.stream().map(MerchantNames::keyOf).toList()), foundKeys.toString());
        assertEquals(RecurrencePeriod.WEEKLY, periodOf(found, "Aqua Delivery"));
        assertEquals(RecurrencePeriod.MONTHLY, periodOf(found, "Beeline"));
        assertEquals(12, found.stream().filter(p -> p.merchant().equals("Beeline")).findFirst().orElseThrow().occurrences());
    }

    @Test
    void doesNotCallFrequentShoppingRecurring() {
        Set<String> foundKeys = recurringDetector.detectRecurringPayments(stored).stream()
                .map(payment -> MerchantNames.keyOf(payment.merchant())).collect(Collectors.toSet());

        assertTrue(Set.of("magnum", "small", "kaspi magazin", "yandex go").stream().noneMatch(foundKeys::contains),
                foundKeys.toString());
    }

    @Test
    void flagsEveryPlantedAnomalyAndDoubleCharge() throws Exception {
        JsonNode truth = JsonMapper.builder().build().readTree(
                new ClassPathResource("datasets/dataset-truth.json").getContentAsString(StandardCharsets.UTF_8));
        Set<String> planted = StreamSupport.stream(truth.get("messy.csv").get("anomalyReferences").spliterator(), false)
                .map(JsonNode::asString).collect(Collectors.toSet());

        Set<String> flagged = anomalyDetector.detectAnomalies(stored).stream()
                .map(item -> item.transaction().reference()).collect(Collectors.toSet());

        assertEquals(20, planted.size());
        assertTrue(flagged.containsAll(planted), "missed: " + planted.stream().filter(r -> !flagged.contains(r)).toList());
    }

    private static RecurrencePeriod periodOf(List<RecurringPayment> payments, String merchant) {
        return payments.stream().filter(p -> p.merchant().equals(merchant)).findFirst().orElseThrow().period();
    }
}
