package kz.smartbudget.analytics;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AnalyticsConfiguration {

    @Bean
    Categorizer categorizer() {
        return new Categorizer(List.of(KeywordStrategy.loadFromClasspath(), new OtherFallbackStrategy()));
    }

    @Bean
    SpendingAggregator spendingAggregator() {
        return new SpendingAggregator();
    }
}
