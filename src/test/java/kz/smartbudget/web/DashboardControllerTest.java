package kz.smartbudget.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kz.smartbudget.ingest.ImportService;
import org.junit.jupiter.api.AfterEach;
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
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ImportService importService;

    @AfterEach
    void cleanDatabase() {
        importService.deleteAllImports();
    }

    @Test
    void emptyDatabaseShowsImportCallToAction() throws Exception {
        mockMvc.perform(get("/").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Сначала импортируйте выписку")))
                .andExpect(content().string(not(containsString("hero-figure"))));
    }

    @Test
    void afterImportShowsTransactionCountCategoriesAndMerchants() throws Exception {
        String csv = new ClassPathResource("datasets/messy.csv").getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        importService.importStatement("messy.csv", csv);

        mockMvc.perform(get("/").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("5 305")))
                .andExpect(content().string(containsString("Продукты")))
                .andExpect(content().string(containsString("Magnum")))
                .andExpect(content().string(containsString("hero-figure")));
    }
}
