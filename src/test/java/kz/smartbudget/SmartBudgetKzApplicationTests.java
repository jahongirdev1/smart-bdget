package kz.smartbudget;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import kz.smartbudget.web.UnlockedSession;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnlockedSession.class)
class SmartBudgetKzApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void showsKazakhTitleByDefault() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Шығындар шолуы")));
    }

    @Test
    void switchesToRussianWithLangParameter() throws Exception {
        mockMvc.perform(get("/anomalies").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Подозрительные расходы")));
    }
}
