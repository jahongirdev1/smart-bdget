package kz.smartbudget.debt;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;

import java.math.BigDecimal;
import java.time.LocalDate;
import javax.sql.DataSource;
import kz.smartbudget.client.ClientForm;
import kz.smartbudget.client.ClientRepository;
import kz.smartbudget.web.UnlockedSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnlockedSession.class)
class DebtsPageTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private DebtRepository debtRepository;

    @Autowired
    private DataSource dataSource;

    private long clientId;

    @BeforeEach
    void addClient() {
        clientId = clientRepository.insertClient(new ClientForm("ИП Нурланов", "", "", ""), LocalDate.of(2026, 1, 1));
    }

    @AfterEach
    void deleteDebtsAndClients() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM receivables");
        jdbc.update("DELETE FROM clients");
    }

    private long addDebt(String total, LocalDate firstDueOn, int installments) throws Exception {
        mockMvc.perform(post("/debts").param("clientId", String.valueOf(clientId)).param("totalKzt", total)
                        .param("issuedOn", firstDueOn.minusMonths(1).toString())
                        .param("firstDueOn", firstDueOn.toString())
                        .param("installments", String.valueOf(installments)).param("note", ""))
                .andExpect(redirectedUrlPattern("/debts/*"));
        return debtRepository.findReceivables().get(0).receivable().id();
    }

    @Test
    void aLongOverduePlanIsListedAsOverdue() throws Exception {
        addDebt("300000", LocalDate.of(2020, 1, 15), 3);

        mockMvc.perform(get("/debts").param("overdue", "true").param("lang", "ru"))
                .andExpect(content().string(containsString("ИП Нурланов")))
                .andExpect(content().string(containsString("Рассрочка · 3 мес.")))
                .andExpect(content().string(containsString("Просрочка")));
    }

    @Test
    void aPaymentAboveTheRemainderIsRefusedAndAValidOneIsRecorded() throws Exception {
        long id = addDebt("50000", LocalDate.of(2030, 1, 1), 1);

        mockMvc.perform(post("/debts/" + id + "/payments").param("lang", "ru")
                        .param("paidOn", "2029-12-20").param("amountKzt", "50000.01"))
                .andExpect(content().string(containsString("не больше остатка")));
        mockMvc.perform(post("/debts/" + id + "/payments").param("paidOn", "2029-12-20").param("amountKzt", "20000"))
                .andExpect(redirectedUrl("/debts/" + id));

        assertEquals(new BigDecimal("20000.00"), debtRepository.findReceivable(id).orElseThrow().paidKzt());
    }

    @Test
    void aFirstPaymentBeforeTheIssueDateIsRejected() throws Exception {
        mockMvc.perform(post("/debts").param("lang", "ru").param("clientId", String.valueOf(clientId))
                        .param("totalKzt", "1000").param("issuedOn", "2026-05-01").param("firstDueOn", "2026-04-01")
                        .param("installments", "1").param("note", ""))
                .andExpect(content().string(containsString("не может быть раньше даты выдачи")));

        assertEquals(0, debtRepository.findReceivables().size());
    }

    @Test
    void aClientWithADebtCannotBeDeleted() throws Exception {
        addDebt("1000", LocalDate.of(2030, 1, 1), 1);

        mockMvc.perform(post("/clients/" + clientId + "/delete"))
                .andExpect(redirectedUrl("/clients?deleteRefused=true"));

        assertEquals(1, clientRepository.findClients("").size());
    }
}
