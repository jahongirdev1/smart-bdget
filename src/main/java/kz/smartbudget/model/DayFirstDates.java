package kz.smartbudget.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Optional;

/** Dates as Kazakhstan documents write them: dd.MM.yyyy, yyyy-MM-dd or dd/MM/yyyy, never month first. */
public final class DayFirstDates {

    private static final List<DateTimeFormatter> FORMATS = List.of(
            strict("dd.MM.uuuu"), strict("uuuu-MM-dd"), strict("dd/MM/uuuu"));

    private DayFirstDates() {
    }

    /** Empty for text in none of the formats or an impossible date (31.02). */
    public static Optional<LocalDate> parse(String text) {
        String trimmed = text == null ? "" : text.strip();
        for (DateTimeFormatter format : FORMATS) {
            try {
                return Optional.of(LocalDate.parse(trimmed, format));
            } catch (DateTimeParseException notThisFormat) {
                continue;
            }
        }
        return Optional.empty();
    }

    private static DateTimeFormatter strict(String pattern) {
        return DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT);
    }
}
