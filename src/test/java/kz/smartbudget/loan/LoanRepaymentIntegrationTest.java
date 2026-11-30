package kz.smartbudget.loan;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import javax.sql.DataSource;
import kz.smartbudget.ingest.ImportService;
import kz.smartbudget.model.Transaction;
import kz.smartbudget.repo.TransactionRepository;
import kz.smartbudget.web.UnlockedSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The business statement holds 12 monthly repayments of 599 089,22 ₸ to Halyk Bank by the Almaty branch. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(UnlockedSession.class)
class LoanRepaymentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ImportService importService;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanDatabase() {
        new JdbcTemplate(dataSource).update("DELETE FROM loans");
        importService.deleteAllImports();
    }

    @Test
    void theLoanFindsEveryRepaymentInTheStatementWhateverItsSpelling() throws Exception {
        importService.importStatement("business.csv", new ClassPathResource("datasets/business.csv")
                .getContentAsString(StandardCharsets.UTF_8));
        long id = loanRepository.insertLoan(new LoanForm("Halyk Bank", new BigDecimal("12000000"),
                new BigDecimal("18"), 24, LocalDate.of(2025, 10, 15), "halyk bank", ""));
        Loan loan = loanRepository.findLoan(id).orElseThrow();

        List<Transaction> repayments = transactionRepository.findAll().stream().filter(loan::isRepaidBy).toList();

        assertEquals(new BigDecimal("599089.22"), loan.monthlyPaymentKzt());
        assertEquals(12, repayments.size());
        assertEquals(new BigDecimal("7189070.64"),
                repayments.stream().map(Transaction::amountKzt).reduce(BigDecimal.ZERO, BigDecimal::add));
        mockMvc.perform(get("/loans/" + id).param("lang", "ru"))
                .andExpect(content().string(containsString("Алматы, пр. Абая 52")))
                .andExpect(content().string(containsString("7 189 071")));
    }
}
