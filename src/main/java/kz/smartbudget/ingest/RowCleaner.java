package kz.smartbudget.ingest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Flow;
import kz.smartbudget.model.Iban;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Money;
import kz.smartbudget.model.Transaction;
import org.springframework.stereotype.Component;

/** Turns one raw row into a transaction or a rejection; stateless, so chunks can be cleaned in parallel. */
@Component
public class RowCleaner {

    private record SignedAmount(Flow flow, BigDecimal value) {
    }

    private static final List<String> HEADER =
            List.of("reference", "date", "account", "amount", "currency", "merchant");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            strictFormat("dd.MM.uuuu"), strictFormat("uuuu-MM-dd"), strictFormat("dd/MM/uuuu"));
    private static final Pattern AMOUNT = Pattern.compile("\\d+(\\.\\d{1,2})?");
    private static final Pattern SPACES = Pattern.compile("[\\s\\u00A0\\u202F]+");
    private static final Map<String, String> CURRENCY_CODES = Map.ofEntries(
            Map.entry("kzt", "KZT"), Map.entry("₸", "KZT"), Map.entry("тенге", "KZT"),
            Map.entry("usd", "USD"), Map.entry("$", "USD"),
            Map.entry("eur", "EUR"), Map.entry("€", "EUR"),
            Map.entry("rub", "RUB"), Map.entry("₽", "RUB"), Map.entry("руб", "RUB"), Map.entry("руб.", "RUB"));

    private final ExchangeRates exchangeRates;

    public RowCleaner(ExchangeRates exchangeRates) {
        this.exchangeRates = exchangeRates;
    }

    public RowOutcome clean(RawRow row) {
        try {
            return new RowOutcome.Accepted(row, buildTransaction(row));
        } catch (RowRejectedException rejection) {
            return new RowOutcome.Rejected(row, rejection.reason());
        }
    }

    private Transaction buildTransaction(RawRow row) {
        List<String> fields = row.fields();
        rejectUnlessStructured(fields);
        String reference = fields.get(0).strip();
        if (reference.isEmpty()) {
            throw new RowRejectedException(RejectionReason.MISSING_REFERENCE);
        }
        LocalDate bookedOn = parseDate(fields.get(1));
        Account account = parseAccount(fields.get(2));
        SignedAmount amount = parseAmount(fields.get(3));
        Currency currency = parseCurrency(fields.get(4));
        String merchant = MerchantNames.normalize(fields.get(5));
        if (merchant.isEmpty()) {
            throw new RowRejectedException(RejectionReason.MISSING_MERCHANT);
        }
        Money original = new Money(amount.value(), currency);
        return Transaction.builder()
                .reference(reference)
                .account(account)
                .bookedOn(bookedOn)
                .flow(amount.flow())
                .original(original)
                .amountKzt(exchangeRates.toKzt(original))
                .merchant(merchant)
                .build();
    }

    private static void rejectUnlessStructured(List<String> fields) {
        if (fields.stream().allMatch(String::isBlank)) {
            throw new RowRejectedException(RejectionReason.EMPTY_ROW);
        }
        if (isHeader(fields)) {
            throw new RowRejectedException(RejectionReason.REPEATED_HEADER);
        }
        if (fields.size() != HEADER.size()) {
            throw new RowRejectedException(RejectionReason.WRONG_COLUMNS);
        }
    }

    private static boolean isHeader(List<String> fields) {
        return fields.size() == HEADER.size()
                && fields.stream().map(field -> field.strip().toLowerCase(Locale.ROOT)).toList().equals(HEADER);
    }

    private static LocalDate parseDate(String text) {
        String trimmed = text.strip();
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(trimmed, format);
            } catch (DateTimeParseException notThisFormat) {
                continue;
            }
        }
        throw new RowRejectedException(RejectionReason.BAD_DATE);
    }

    private static Account parseAccount(String text) {
        try {
            Iban iban = new Iban(SPACES.matcher(text).replaceAll(""));
            return new Account(iban, "Card " + iban.value().substring(iban.value().length() - 4));
        } catch (IllegalArgumentException invalidIban) {
            throw new RowRejectedException(RejectionReason.BAD_ACCOUNT);
        }
    }

    /** Reads "-12 500,50" as an expense of 12500.50. */
    private static SignedAmount parseAmount(String text) {
        String digits = SPACES.matcher(text).replaceAll("").replace(',', '.');
        Flow flow = digits.startsWith("-") ? Flow.EXPENSE : Flow.INCOME;
        String unsigned = digits.startsWith("-") || digits.startsWith("+") ? digits.substring(1) : digits;
        if (!AMOUNT.matcher(unsigned).matches()) {
            throw new RowRejectedException(RejectionReason.BAD_AMOUNT);
        }
        return new SignedAmount(flow, new BigDecimal(unsigned));
    }

    private static Currency parseCurrency(String text) {
        String code = CURRENCY_CODES.get(text.strip().toLowerCase(Locale.ROOT));
        if (code == null) {
            throw new RowRejectedException(RejectionReason.BAD_CURRENCY);
        }
        return Currency.getInstance(code);
    }

    private static DateTimeFormatter strictFormat(String pattern) {
        return DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT);
    }
}
