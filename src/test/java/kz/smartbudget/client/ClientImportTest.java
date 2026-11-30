package kz.smartbudget.client;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import kz.smartbudget.spreadsheet.Xlsx;
import kz.smartbudget.web.UnlockedSession;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnlockedSession.class)
class ClientImportTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void deleteClients() {
        new JdbcTemplate(dataSource).update("DELETE FROM clients");
    }

    private static MockMultipartFile xlsx(Consumer<Worksheet> fill) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Workbook workbook = new Workbook(bytes, "test", "1.0");
        Worksheet sheet = workbook.newWorksheet("Clients");
        List<String> headers = List.of("Имя", "Телефон", "ИИН/БИН", "Заметка");
        IntStream.range(0, headers.size()).forEach(column -> sheet.value(0, column, headers.get(column)));
        fill.accept(sheet);
        workbook.finish();
        return new MockMultipartFile("file", "clients.xlsx", null, bytes.toByteArray());
    }

    @Test
    void validRowsAreAddedAndBadOrRepeatedOnesAreReportedByExcelRow() throws Exception {
        clientRepository.insertClient(new ClientForm("Уже есть", "", "180940012345", ""), LocalDate.of(2026, 1, 1));
        MockMultipartFile file = xlsx(sheet -> {
            sheet.value(1, 0, "ТОО «Новый клиент»");
            sheet.value(1, 1, "+7 701 000 00 01");
            sheet.value(2, 0, "Алия Нурова");
            sheet.value(2, 2, 50312600789L);
            sheet.value(3, 0, "Неверный ИИН");
            sheet.value(3, 2, "12345");
            sheet.value(4, 0, "Тот же БИН");
            sheet.value(4, 2, "180940012345");
            sheet.value(6, 0, "ТОО «Новый клиент»");
            sheet.value(6, 1, "+7 (701) 000-00-01");
        });

        mockMvc.perform(multipart("/clients/import").file(file).param("lang", "ru"))
                .andExpect(content().string(containsString("ИИН/БИН — ровно 12 цифр")))
                .andExpect(content().string(containsString("Пропущенные повторы, строки: 5, 7")));

        Map<String, String> iinByName = clientRepository.findClients("").stream()
                .collect(Collectors.toMap(Client::name, client -> String.valueOf(client.iinBin())));
        assertEquals(3, iinByName.size());
        assertEquals("050312600789", iinByName.get("Алия Нурова"), "Excel drops the leading zero of a numeric IIN");
    }

    @Test
    void aFileThatIsNotXlsxIsRefusedWithAHint() throws Exception {
        MockMultipartFile csv = new MockMultipartFile("file", "clients.csv", "text/csv", "name\nАлия".getBytes());

        mockMvc.perform(multipart("/clients/import").file(csv).param("lang", "ru"))
                .andExpect(content().string(containsString("Нужен файл Excel в формате .xlsx")));
        assertEquals(0, clientRepository.findClients("").size());
    }

    @Test
    void theTemplateIsAnXlsxWithLocalisedHeadersAndNoClients() throws Exception {
        byte[] template = mockMvc.perform(get("/clients/import/template.xlsx").param("lang", "ru"))
                .andReturn().getResponse().getContentAsByteArray();

        assertEquals(List.of(), Xlsx.readDataRows(new ByteArrayInputStream(template)));
        try (var workbook = new org.dhatim.fastexcel.reader.ReadableWorkbook(new ByteArrayInputStream(template))) {
            assertEquals("Имя / название", workbook.getFirstSheet().read().get(0).getCellText(0));
        }
    }
}
