package kz.smartbudget.analytics;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AnalyticsConfiguration {

    @Bean
    Categorizer categorizer() {
        return new Categorizer(List.of(
                new IncomeStrategy(), KeywordStrategy.loadFromClasspath(), new OtherFallbackStrategy()));
    }

    @Bean
    SpendingAggregator spendingAggregator() {
        return new SpendingAggregator();
    }

    @Bean
    ProfitCalculator profitCalculator() {
        return new ProfitCalculator();
    }

    @Bean
    RecurringDetector recurringDetector() {
        return new RecurringDetector();
    }

    @Bean
    AnomalyDetector anomalyDetector() {
        return new AnomalyDetector(List.of(new RobustZScoreRule(), new DuplicateChargeRule(), new NewMerchantLargeRule()));
    }
}
