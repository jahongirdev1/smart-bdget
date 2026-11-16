package kz.smartbudget.filter;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;
import org.springframework.stereotype.Component;

/**
 * Named filters shown in the transactions page. A new preset is one {@code preset(...)} line below plus
 * {@code preset.<key>} in both message bundles.
 */
@Component
public final class FilterCatalog {

    private record Preset(String key, Predicate<Transaction> predicate) {
    }

    private static final BigDecimal LARGE_KZT = new BigDecimal("100000");
    private static final BigDecimal SMALL_KZT = new BigDecimal("1000");
    private static final List<String> ONLINE_SHOPS = List.of("wildberries", "ozon", "lamoda", "steam", "kaspi magazin");

    private static final List<Preset> PRESETS = List.of(
            preset("large", transaction -> transaction.amountKzt().compareTo(LARGE_KZT) > 0),
            preset("small", transaction -> transaction.amountKzt().compareTo(SMALL_KZT) < 0),
            preset("foreign", transaction -> !transaction.original().currency().getCurrencyCode().equals("KZT")),
            preset("weekend", transaction -> Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                    .contains(transaction.bookedOn().getDayOfWeek())),
            preset("online", transaction -> ONLINE_SHOPS.stream()
                    .anyMatch(MerchantNames.keyOf(transaction.merchant())::contains)));

    private final Map<String, Predicate<Transaction>> predicatesByKey = PRESETS.stream().collect(
            Collectors.toMap(Preset::key, Preset::predicate, (first, second) -> first, LinkedHashMap::new));

    private static Preset preset(String key, Predicate<Transaction> predicate) {
        return new Preset(key, predicate);
    }

    public List<String> presetKeys() {
        return List.copyOf(predicatesByKey.keySet());
    }

    public boolean hasPreset(String key) {
        return predicatesByKey.containsKey(key);
    }

    public Predicate<Transaction> presetPredicate(String key) {
        return predicatesByKey.get(key);
    }
}
