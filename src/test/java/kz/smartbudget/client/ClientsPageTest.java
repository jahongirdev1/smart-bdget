package kz.smartbudget.client;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import javax.sql.DataSource;
import kz.smartbudget.web.UnlockedSession;
import org.junit.jupiter.api.AfterEach;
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
class ClientsPageTest {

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

    private void addClient(String name, String phone, String iinBin) throws Exception {
        mockMvc.perform(post("/clients").param("name", name).param("phone", phone).param("iinBin", iinBin)
                        .param("note", ""))
                .andExpect(redirectedUrl("/clients"));
    }

    @Test
    void anAddedClientIsListedWithBlankOptionalFieldsStoredAsNull() throws Exception {
        addClient("ТОО Алма Трейд", "", "");

        Client stored = clientRepository.findClients("").get(0);
        assertEquals("ТОО Алма Трейд", stored.name());
        assertEquals(null, stored.phone());
        mockMvc.perform(get("/clients").param("lang", "ru"))
                .andExpect(content().string(containsString("ТОО Алма Трейд")));
    }

    @Test
    void anElevenDigitIinIsRejectedAndNothingIsSaved() throws Exception {
        mockMvc.perform(post("/clients").param("lang", "ru").param("name", "Айгерим")
                        .param("phone", "").param("iinBin", "90010150012").param("note", ""))
                .andExpect(content().string(containsString("ровно 12 цифр")));

        assertEquals(0, clientRepository.findClients("").size());
    }

    @Test
    void searchMatchesPartOfNameInAnyCaseOrPhone() throws Exception {
        addClient("Айгерим Сапарова", "+7 701 555 12 34", "900101500123");
        addClient("Берик Нурланов", "+7 777 000 00 01", "");

        assertEquals(1, clientRepository.findClients("айгерим").size());
        assertEquals(1, clientRepository.findClients("555 12").size());
        mockMvc.perform(get("/clients").param("q", "берик"))
                .andExpect(content().string(containsString("Берик Нурланов")))
                .andExpect(content().string(not(containsString("Айгерим"))));
    }

    @Test
    void editAndDeleteChangeTheStoredClient() throws Exception {
        addClient("Старое имя", "", "");
        long id = clientRepository.findClients("").get(0).id();

        mockMvc.perform(post("/clients/" + id).param("name", "Новое имя").param("phone", "")
                .param("iinBin", "").param("note", "VIP")).andExpect(redirectedUrl("/clients"));
        assertEquals("VIP", clientRepository.findClient(id).orElseThrow().note());

        mockMvc.perform(post("/clients/" + id + "/delete")).andExpect(redirectedUrl("/clients"));
        assertEquals(0, clientRepository.findClients("").size());
    }
}
