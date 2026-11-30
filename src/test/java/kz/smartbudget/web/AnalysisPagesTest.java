package kz.smartbudget.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import kz.smartbudget.ingest.ImportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnlockedSession.class)
class AnalysisPagesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ImportService importService;

    @BeforeEach
    void importCsv() throws Exception {
        importService.importStatement("messy.csv",
                new ClassPathResource("datasets/messy.csv").getContentAsString(StandardCharsets.UTF_8));
    }

    @AfterEach
    void cleanDatabase() {
        importService.deleteAllImports();
    }

    @Test
    void recurringPageListsPlantedSubscriptionsInRussian() throws Exception {
        mockMvc.perform(get("/recurring").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Beeline")))
                .andExpect(content().string(containsString("Ежемесячно")))
                .andExpect(content().string(containsString("Еженедельно")));
    }

    @Test
    void anomaliesPageShowsBiggestPlantedPurchaseWithLocalizedReason() throws Exception {
        mockMvc.perform(get("/anomalies").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sulpak")))
                .andExpect(content().string(containsString("Необычно крупная сумма для этого продавца")));
    }

    @Test
    void transactionsPageFiltersByCategoryAndShowsMatchCount() throws Exception {
        mockMvc.perform(get("/transactions").param("category", "FITNESS").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>12</strong>")))
                .andExpect(content().string(containsString("Fitness Zone")));
    }

    @Test
    void transactionsPagePaginatesAndClampsPageNumber() throws Exception {
        mockMvc.perform(get("/transactions").param("page", "2"))
                .andExpect(content().string(containsString("2 / 107")));
        mockMvc.perform(get("/transactions").param("page", "9999"))
                .andExpect(content().string(containsString("107 / 107")));
    }

    @Test
    void transactionsPageKeepsFilterValuesInTheForm() throws Exception {
        mockMvc.perform(get("/transactions").param("preset", "large").param("merchant", "tech").param("lang", "ru"))
                .andExpect(content().string(containsString("value=\"tech\"")))
                .andExpect(content().string(containsString("Крупные расходы")));
    }

    @Test
    void presetThatMatchesNothingShowsEmptyMessage() throws Exception {
        mockMvc.perform(get("/transactions").param("merchant", "no-such-shop").param("lang", "ru"))
                .andExpect(content().string(containsString("Нет транзакций, подходящих под фильтр")));
    }
}
