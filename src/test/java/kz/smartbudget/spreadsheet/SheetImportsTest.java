package kz.smartbudget.spreadsheet;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.function.Consumer;
import javax.sql.DataSource;
import kz.smartbudget.client.ClientForm;
import kz.smartbudget.client.ClientRepository;
import kz.smartbudget.debt.DebtRepository;
import kz.smartbudget.debt.Receivable;
import kz.smartbudget.loan.Loan;
import kz.smartbudget.loan.LoanRepository;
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
class SheetImportsTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private DebtRepository debtRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanDatabase() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM receivables");
        jdbc.update("DELETE FROM clients");
        jdbc.update("DELETE FROM loans");
    }

    /** Row 1 is a header, as in the downloadable template. */
    private static MockMultipartFile xlsx(Consumer<Worksheet> fill) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Workbook workbook = new Workbook(bytes, "test", "1.0");
        Worksheet sheet = workbook.newWorksheet("Data");
        sheet.value(0, 0, "header");
        fill.accept(sheet);
        workbook.finish();
        return new MockMultipartFile("file", "data.xlsx", null, bytes.toByteArray());
    }

    private void addClient(String name, String iinBin) {
        clientRepository.insertClient(new ClientForm(name, "", iinBin, ""), LocalDate.of(2026, 1, 1));
    }

    @Test
    void debtsFindTheirClientByIinOrNameAndReadExcelOrTextDates() throws Exception {
        addClient("ТОО «Алма Трейд»", "180940012345");
        addClient("Айгерим", "");
        addClient("Берик", "");
        addClient("Берик", "");
        MockMultipartFile file = xlsx(sheet -> {
            sheet.value(1, 0, "180940012345");
            sheet.value(1, 1, 1200000);
            sheet.value(1, 2, LocalDate.of(2026, 1, 10));
            sheet.value(1, 3, LocalDate.of(2026, 2, 10));
            sheet.value(1, 4, 12);
            sheet.value(2, 0, "айгерим");
            sheet.value(2, 1, "85 000,50");
            sheet.value(2, 2, "01.03.2026");
            sheet.value(2, 3, "2026-04-01");
            sheet.value(3, 0, "Нет такого");
            sheet.value(3, 1, 1000);
            sheet.value(3, 2, "01.03.2026");
            sheet.value(3, 3, "01.04.2026");
            sheet.value(4, 0, "Берик");
            sheet.value(4, 1, 1000);
            sheet.value(4, 2, "01.03.2026");
            sheet.value(4, 3, "01.02.2026");
        });

        mockMvc.perform(multipart("/debts/import").file(file).param("lang", "ru"))
                .andExpect(content().string(containsString("клиент не найден в базе")))
                .andExpect(content().string(containsString("несколько клиентов с таким именем")))
                .andExpect(content().string(containsString("первый платёж раньше даты выдачи")));

        var debts = debtRepository.findReceivables().stream().map(DebtRepository.ReceivableWithPaid::receivable)
                .toList();
        assertEquals(2, debts.size());
        Receivable plain = debts.stream().filter(debt -> debt.clientName().equals("Айгерим")).findFirst().orElseThrow();
        assertEquals(new BigDecimal("85000.50"), plain.totalKzt());
        assertEquals(1, plain.installments(), "a blank number of payments is one plain debt");
        assertEquals(LocalDate.of(2026, 4, 1), plain.firstDueOn());
    }

    @Test
    void reimportingTheSameDebtsAddsNothing() throws Exception {
        addClient("Айгерим", "");
        MockMultipartFile file = xlsx(sheet -> {
            sheet.value(1, 0, "Айгерим");
            sheet.value(1, 1, 50000);
            sheet.value(1, 2, "01.03.2026");
            sheet.value(1, 3, "01.04.2026");
        });

        mockMvc.perform(multipart("/debts/import").file(file));
        mockMvc.perform(multipart("/debts/import").file(file).param("lang", "ru"))
                .andExpect(content().string(containsString("Пропущенные повторы, строки: 2")));

        assertEquals(1, debtRepository.findReceivables().size());
    }

    @Test
    void loansTakeTheBankAsKeywordWhenBlankAndRejectAFractionalTerm() throws Exception {
        MockMultipartFile file = xlsx(sheet -> {
            sheet.value(1, 0, "Halyk Bank");
            sheet.value(1, 1, 12000000);
            sheet.value(1, 2, "18,5");
            sheet.value(1, 3, 24);
            sheet.value(1, 4, LocalDate.of(2025, 10, 15));
            sheet.value(2, 0, "Kaspi Bank");
            sheet.value(2, 1, 5000000);
            sheet.value(2, 2, 16);
            sheet.value(2, 3, 12.5);
            sheet.value(2, 4, "01.11.2026");
        });

        mockMvc.perform(multipart("/loans/import").file(file).param("lang", "ru"))
                .andExpect(content().string(containsString("срок — целое число месяцев")));

        Loan halyk = loanRepository.findLoans().get(0);
        assertEquals(1, loanRepository.findLoans().size());
        assertEquals("Halyk Bank", halyk.statementKeyword());
        assertEquals(0, new BigDecimal("18.5").compareTo(halyk.annualRatePercent()));
    }
}
