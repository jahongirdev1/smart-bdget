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

/** Both sample statements loaded together: two consecutive years of the same person's spending. */
@SpringBootTest
class CombinedStatementsIntegrationTest {

    private static final List<String> SUBSCRIPTIONS = List.of(
            "Beeline", "Kazakhtelecom", "Yandex Plus", "Fitness Zone", "Netflix", "Apple iCloud", "Aqua Delivery");
    private static final List<String> ONE_OFF_MERCHANTS = List.of(
            "Sunlight", "Air Astana", "Booking.com", "Navat", "Tiffany", "Emirates", "Hilton Almaty", "Ritz Grill");

    @Autowired
    private ImportService importService;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private RecurringDetector recurringDetector;

    @Autowired
    private AnomalyDetector anomalyDetector;

    private List<Transaction> stored;

    private static String sample(String name) throws Exception {
        return new ClassPathResource("datasets/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    @BeforeEach
    void importBothFiles() throws Exception {
        importService.importStatement("messy.csv", sample("messy.csv"));
        importService.importStatement("messy.json", sample("messy.json"));
        stored = transactionRepository.findAll();
    }

    @AfterEach
    void cleanDatabase() {
        importService.deleteAllImports();
    }

    @Test
    void subscriptionsKeepTheirRhythmAcrossTwoYears() {
        List<RecurringPayment> found = recurringDetector.detectRecurringPayments(stored);

        RecurringPayment beeline = found.stream().filter(p -> p.merchant().equals("Beeline")).findFirst().orElseThrow();
        RecurringPayment aqua = found.stream().filter(p -> p.merchant().equals("Aqua Delivery")).findFirst().orElseThrow();
        assertEquals(RecurrencePeriod.MONTHLY, beeline.period());
        assertEquals(24, beeline.occurrences());
        assertEquals(RecurrencePeriod.WEEKLY, aqua.period());
        assertEquals(104, aqua.occurrences());
    }

    @Test
    void noSubscriptionIsFlaggedAsADoubleCharge() {
        Set<String> flaggedMerchants = anomalyDetector.detectAnomalies(stored).stream()
                .map(item -> MerchantNames.keyOf(item.transaction().merchant())).collect(Collectors.toSet());

        assertTrue(SUBSCRIPTIONS.stream().map(MerchantNames::keyOf).noneMatch(flaggedMerchants::contains),
                flaggedMerchants.toString());
    }

    @Test
    void everyOneOffLargePaymentIsFlaggedAsNewMerchant() {
        Set<String> newMerchants = anomalyDetector.detectAnomalies(stored).stream()
                .filter(item -> item.reasons().contains(AnomalyReason.NEW_MERCHANT_LARGE))
                .map(item -> MerchantNames.keyOf(item.transaction().merchant())).collect(Collectors.toSet());

        assertEquals(ONE_OFF_MERCHANTS.stream().map(MerchantNames::keyOf).collect(Collectors.toSet()), newMerchants);
    }

    @Test
    void everyPlantedAnomalyOfBothFilesIsFlagged() throws Exception {
        JsonNode truth = JsonMapper.builder().build().readTree(sample("dataset-truth.json"));
        Set<String> planted = Set.of("messy.csv", "messy.json").stream()
                .flatMap(file -> StreamSupport.stream(truth.get(file).get("anomalyReferences").spliterator(), false))
                .map(JsonNode::asString).collect(Collectors.toSet());

        Set<String> flagged = anomalyDetector.detectAnomalies(stored).stream()
                .map(item -> item.transaction().reference()).collect(Collectors.toSet());

        assertEquals(40, planted.size());
        assertTrue(flagged.containsAll(planted), "missed: " + planted.stream().filter(r -> !flagged.contains(r)).toList());
    }
}
