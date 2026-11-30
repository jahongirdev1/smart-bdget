package kz.smartbudget.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import kz.smartbudget.security.PinGate;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/** Page tests start behind an entered PIN, as the owner sees the pages; the gate itself is tested in PinFlowTest. */
@TestConfiguration
public class UnlockedSession {

    @Bean
    MockMvcBuilderCustomizer unlockedSessionByDefault() {
        return builder -> builder.defaultRequest(get("/").sessionAttr(PinGate.UNLOCKED_ATTRIBUTE, Boolean.TRUE));
    }
}
