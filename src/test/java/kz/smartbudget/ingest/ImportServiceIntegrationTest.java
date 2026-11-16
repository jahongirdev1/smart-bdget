package kz.smartbudget.ingest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Transaction;
import kz.smartbudget.repo.TransactionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

@SpringBootTest
class ImportServiceIntegrationTest {

    @Autowired
    private ImportService importService;

    @Autowired
    private TransactionRepository transactionRepository;

    @AfterEach
    void cleanDatabase() {
        importService.deleteAllImports();
    }

    private static String sample(String name) throws Exception {
        return new ClassPathResource("datasets/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void messyCsvYieldsPlantedAcceptedAndRejectedCounts() throws Exception {
        ImportResult result = importService.importStatement("messy.csv", sample("messy.csv"));

        Map<RejectionReason, Integer> planted = new EnumMap<>(RejectionReason.class);
        planted.put(RejectionReason.EMPTY_ROW, 150);
        planted.put(RejectionReason.REPEATED_HEADER, 5);
        planted.put(RejectionReason.WRONG_COLUMNS, 80);
        planted.put(RejectionReason.BAD_DATE, 120);
        planted.put(RejectionReason.BAD_AMOUNT, 120);
        planted.put(RejectionReason.BAD_CURRENCY, 60);
        planted.put(RejectionReason.MISSING_MERCHANT, 60);
        planted.put(RejectionReason.DUPLICATE_REFERENCE, 100);

        assertEquals(6000, result.totalRows());
        assertEquals(5305, result.acceptedRows());
        assertEquals(planted, result.rejectedByReason());
        assertEquals(5305, transactionRepository.findAll().size());
    }

    @Test
    void messyJsonYieldsPlantedAcceptedCount() throws Exception {
        ImportResult result = importService.importStatement("messy.json", sample("messy.json"));

        assertEquals(1500, result.totalRows());
        assertEquals(1355, result.acceptedRows());
        assertEquals(145, result.rejectedRows());
    }

    @Test
    void importCategorizesEveryTransactionAndPlantedRecurringMerchants() throws Exception {
        importService.importStatement("messy.csv", sample("messy.csv"));

        List<Transaction> stored = transactionRepository.findAll();

        assertEquals(0, stored.stream().filter(t -> t.category() == Category.UNCATEGORIZED).count());
        assertEquals(12, stored.stream().filter(t -> t.merchant().equals("Beeline")).count());
        assertEquals(12, stored.stream()
                .filter(t -> t.merchant().equals("Beeline") && t.category() == Category.TELECOM).count());
        assertEquals(12, stored.stream()
                .filter(t -> t.merchant().equals("Fitness Zone") && t.category() == Category.FITNESS).count());
        assertEquals(52, stored.stream()
                .filter(t -> t.merchant().equals("Aqua Delivery") && t.category() == Category.UTILITIES).count());
    }

    @Test
    void importingSameFileTwiceReplacesInsteadOfDuplicating() throws Exception {
        importService.importStatement("messy.json", sample("messy.json"));
        importService.importStatement("messy.json", sample("messy.json"));

        assertEquals(1355, transactionRepository.findAll().size());
    }
}
