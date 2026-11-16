package kz.smartbudget.analytics;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Matches when the merchant key contains a keyword; the first category in enum order that matches wins. */
public final class KeywordStrategy implements CategorizationStrategy {

    private final Map<Category, List<String>> keywordsByCategory;

    public KeywordStrategy(Map<Category, List<String>> keywordsByCategory) {
        this.keywordsByCategory = new EnumMap<>(keywordsByCategory);
    }

    public static KeywordStrategy loadFromClasspath() {
        try (InputStream stream = new ClassPathResource("categories.json").getInputStream()) {
            Map<String, List<String>> raw = JsonMapper.builder().build()
                    .readValue(stream, new TypeReference<Map<String, List<String>>>() { });
            return new KeywordStrategy(raw.entrySet().stream().collect(Collectors.toMap(
                    entry -> Category.valueOf(entry.getKey()),
                    Map.Entry::getValue,
                    (first, second) -> first,
                    () -> new EnumMap<>(Category.class))));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read categories.json", e);
        }
    }

    @Override
    public Category categorize(Transaction transaction) {
        String merchantKey = MerchantNames.keyOf(transaction.merchant());
        return keywordsByCategory.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(merchantKey::contains))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(Category.UNCATEGORIZED);
    }
}
