package kz.smartbudget.security;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PinFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void forgetPin() {
        new JdbcTemplate(dataSource).update("DELETE FROM app_pin");
    }

    private MockHttpSession setUpPin(String pin) throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/pin/setup").session(session).param("pin", pin).param("confirmation", pin))
                .andExpect(redirectedUrl("/"));
        return session;
    }

    private void enterWrongPin(MockHttpSession session) throws Exception {
        mockMvc.perform(post("/pin").session(session).param("pin", "0000")).andExpect(status().isOk());
    }

    @Test
    void withoutAPinEveryPageLeadsToSetup() throws Exception {
        mockMvc.perform(get("/transactions")).andExpect(redirectedUrl("/pin/setup"));
        mockMvc.perform(get("/pin")).andExpect(redirectedUrl("/pin/setup"));
    }

    @Test
    void setupRejectsAMismatchOrNonDigits() throws Exception {
        mockMvc.perform(post("/pin/setup").param("pin", "1234").param("confirmation", "1243").param("lang", "ru"))
                .andExpect(content().string(containsString("PIN-коды не совпадают")));
        mockMvc.perform(post("/pin/setup").param("pin", "12a4").param("confirmation", "12a4").param("lang", "ru"))
                .andExpect(content().string(containsString("ровно из 4 цифр")));
    }

    @Test
    void settingThePinUnlocksUnderANewSessionId() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String idBefore = session.getId();

        mockMvc.perform(post("/pin/setup").session(session).param("pin", "4821").param("confirmation", "4821"))
                .andExpect(redirectedUrl("/"));

        assertNotEquals(idBefore, session.getId());
        mockMvc.perform(get("/branches").session(session)).andExpect(status().isOk());
    }

    @Test
    void aNewSessionMustEnterThePinAndTheRightOneUnlocks() throws Exception {
        setUpPin("4821");
        MockHttpSession fresh = new MockHttpSession();

        mockMvc.perform(get("/").session(fresh)).andExpect(redirectedUrl("/pin"));
        mockMvc.perform(post("/pin").session(fresh).param("pin", "4821")).andExpect(redirectedUrl("/"));
        mockMvc.perform(get("/").session(fresh)).andExpect(status().isOk());
    }

    @Test
    void lockingEndsTheUnlock() throws Exception {
        MockHttpSession session = setUpPin("4821");

        mockMvc.perform(post("/pin/lock").session(session)).andExpect(redirectedUrl("/pin"));

        assertTrue(session.isInvalid());
    }

    @Test
    void fiveWrongPinsLockEvenTheRightOneOut() throws Exception {
        setUpPin("4821");
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/pin").session(session).param("pin", "1111").param("lang", "ru"))
                .andExpect(content().string(containsString("Осталось попыток: 4")));
        for (int attempt = 2; attempt <= 5; attempt++) {
            enterWrongPin(session);
        }

        mockMvc.perform(post("/pin").session(session).param("pin", "4821").param("lang", "ru"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Слишком много неверных попыток")));
        assertNull(session.getAttribute(PinGate.UNLOCKED_ATTRIBUTE));
    }

    @Test
    void changingThePinNeedsTheCurrentOne() throws Exception {
        MockHttpSession session = setUpPin("4821");

        mockMvc.perform(post("/pin/change").session(session).param("lang", "ru")
                        .param("current", "9999").param("pin", "5555").param("confirmation", "5555"))
                .andExpect(content().string(containsString("Осталось попыток: 4")));
        mockMvc.perform(post("/pin/change").session(session).param("lang", "ru")
                        .param("current", "4821").param("pin", "5555").param("confirmation", "5555"))
                .andExpect(content().string(containsString("PIN-код изменён")));

        MockHttpSession fresh = new MockHttpSession();
        mockMvc.perform(post("/pin").session(fresh).param("pin", "5555")).andExpect(redirectedUrl("/"));
    }
}
