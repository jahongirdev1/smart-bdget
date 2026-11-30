package kz.smartbudget.security;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SecurityConfiguration implements WebMvcConfigurer {

    private final PinGate pinGate;

    public SecurityConfiguration(PinGate pinGate) {
        this.pinGate = pinGate;
    }

    /** Kazakhstan time: "today", due dates and overdue days follow the local calendar day, not UTC. */
    @Bean
    static Clock clock() {
        return Clock.system(ZoneId.of("Asia/Almaty"));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(pinGate).excludePathPatterns("/pin", "/pin/setup", "/css/**", "/js/**", "/error", "/mobile");
    }
}
