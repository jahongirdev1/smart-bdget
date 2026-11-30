package kz.smartbudget.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kz.smartbudget.tools.DatasetGenerator.Format;
import kz.smartbudget.tools.DatasetGenerator.GeneratedDataset;
import org.junit.jupiter.api.Test;

class DatasetGeneratorTest {

    private static final long SEED = 20260101L;

    @Test
    void csvHasHeaderPlusExactlyRequestedRows() {
        GeneratedDataset csv = new DatasetGenerator(SEED).generate(Format.CSV, 6000);

        List<String> lines = csv.content().lines().toList();

        assertEquals("reference,date,account,amount,currency,merchant", lines.get(0));
        assertEquals(6001, lines.size());
    }

    @Test
    void sameSeedProducesSameBytes() {
        String first = new DatasetGenerator(SEED).generate(Format.CSV, 1000).content();
        String second = new DatasetGenerator(SEED).generate(Format.CSV, 1000).content();

        assertEquals(first, second);
    }

    @Test
    void everyAnomalyReferenceAppearsInTheFile() {
        GeneratedDataset csv = new DatasetGenerator(SEED).generate(Format.CSV, 6000);

        assertEquals(20, csv.anomalyReferences().size());
        csv.anomalyReferences().forEach(reference -> assertTrue(csv.content().contains(reference + ","), reference));
    }

    @Test
    void recurringMerchantsAreTheSevenPlantedOnes() {
        GeneratedDataset csv = new DatasetGenerator(SEED).generate(Format.CSV, 6000);

        assertEquals(
                List.of("Beeline", "Kazakhtelecom", "Yandex Plus", "Fitness Zone", "Netflix", "Apple iCloud",
                        "Aqua Delivery"),
                csv.recurringMerchants());
    }

    @Test
    void jsonIsAnArrayWithOneObjectPerRow() {
        GeneratedDataset json = new DatasetGenerator(SEED).generate(Format.JSON, 1500);

        long objects = json.content().lines().filter(line -> line.trim().startsWith("{")).count();

        assertEquals(1500, objects);
        assertTrue(json.content().startsWith("["));
    }

    @Test
    void businessStatementHasThreeBranchesAndItsPlannedDefects() {
        GeneratedDataset business = new DatasetGenerator(SEED).generateBusiness();

        assertEquals(3, business.branchesByIban().size());
        assertEquals(45, business.totalRows() - business.expectedAccepted());
    }

    @Test
    void acceptedPlusRejectedEqualsTotalRows() {
        GeneratedDataset csv = new DatasetGenerator(SEED).generate(Format.CSV, 6000);

        int rejected = csv.expectedRejected().values().stream().mapToInt(Integer::intValue).sum();

        assertEquals(695, rejected);
        assertEquals(5305, csv.expectedAccepted());
    }
}
