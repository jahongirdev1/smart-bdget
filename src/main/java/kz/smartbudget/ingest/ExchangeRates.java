package kz.smartbudget.ingest;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import kz.smartbudget.model.Money;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Fixed illustrative rates (KZT per one unit) from {@code rates.json}, not live National Bank quotes. */
public final class ExchangeRates {

    private final Map<String, BigDecimal> kztPerUnit;

    public ExchangeRates(Map<String, BigDecimal> kztPerUnit) {
        this.kztPerUnit = Map.copyOf(kztPerUnit);
    }

    public static ExchangeRates loadFromClasspath() {
        JsonMapper mapper = JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();
        try (InputStream stream = new ClassPathResource("rates.json").getInputStream()) {
            return new ExchangeRates(mapper.readValue(stream, new TypeReference<Map<String, BigDecimal>>() { }));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read rates.json", e);
        }
    }

    public BigDecimal toKzt(Money money) {
        BigDecimal rate = kztPerUnit.get(money.currency().getCurrencyCode());
        if (rate == null) {
            throw new IllegalArgumentException("No rate for " + money.currency());
        }
        return money.amount().multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
