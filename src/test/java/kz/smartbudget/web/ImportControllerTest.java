package kz.smartbudget.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kz.smartbudget.ingest.ImportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnlockedSession.class)
class ImportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ImportService importService;

    @AfterEach
    void cleanDatabase() {
        importService.deleteAllImports();
    }

    @Test
    void sampleImportShowsCountsAndLocalizedReasons() throws Exception {
        mockMvc.perform(post("/import/sample").param("name", "messy.csv").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("5305")))
                .andExpect(content().string(containsString("Пустая строка")));
    }

    @Test
    void uploadOfTextFileWithWrongExtensionShowsFormatError() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        mockMvc.perform(multipart("/import").file(file).param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Неверный формат файла")));
    }

    @Test
    void unknownSampleNameIsRefused() throws Exception {
        mockMvc.perform(post("/import/sample").param("name", "../application.properties").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Неизвестный набор данных")));
    }
}
