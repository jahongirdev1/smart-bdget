package kz.smartbudget.security;

import java.time.Clock;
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

    @Bean
    static Clock clock() {
        return Clock.systemUTC();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(pinGate).excludePathPatterns("/pin", "/pin/setup", "/css/**", "/error", "/mobile");
    }
}
