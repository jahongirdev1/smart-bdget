package kz.smartbudget.filter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.MerchantNames;
import org.springframework.format.annotation.DateTimeFormat;

/** Filter form values; a null or blank field means "do not filter on this". */
public record TransactionQuery(
        Category category,
        BigDecimal minKzt,
        BigDecimal maxKzt,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        String merchant,
        String currency,
        String preset,
        String branch) {

    /** {@code branch} is an {@link kz.smartbudget.model.Iban#fingerprint()}. */
    public TransactionFilter toFilter(FilterCatalog catalog) {
        TransactionFilter filter = TransactionFilter.all();
        filter = isBlank(branch) ? filter : filter.and(transaction ->
                transaction.account().iban().fingerprint().equals(branch.strip()));
        filter = category == null ? filter : filter.and(transaction -> transaction.category() == category);
        filter = minKzt == null ? filter : filter.and(transaction -> transaction.amountKzt().compareTo(minKzt) >= 0);
        filter = maxKzt == null ? filter : filter.and(transaction -> transaction.amountKzt().compareTo(maxKzt) <= 0);
        filter = from == null ? filter : filter.and(transaction -> !transaction.bookedOn().isBefore(from));
        filter = to == null ? filter : filter.and(transaction -> !transaction.bookedOn().isAfter(to));
        filter = isBlank(merchant) ? filter : filter.and(transaction ->
                MerchantNames.keyOf(transaction.merchant()).contains(merchant.strip().toLowerCase(Locale.ROOT)));
        filter = isBlank(currency) ? filter : filter.and(transaction ->
                transaction.original().currency().getCurrencyCode().equalsIgnoreCase(currency.strip()));
        return catalog.hasPreset(preset) ? filter.and(catalog.presetPredicate(preset)) : filter;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
