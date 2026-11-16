package kz.smartbudget.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class MerchantNames {

    private static final Pattern WHITESPACE = Pattern.compile("[\\s\\u00A0\\u202F]+");

    private MerchantNames() {
    }

    /** Collapses whitespace; a name typed all in one case becomes Title Case, mixed case is kept (inDrive). */
    public static String normalize(String rawName) {
        String collapsed = WHITESPACE.matcher(rawName).replaceAll(" ").strip();
        boolean singleCase = collapsed.equals(collapsed.toUpperCase(Locale.ROOT))
                || collapsed.equals(collapsed.toLowerCase(Locale.ROOT));
        return singleCase ? toTitleCase(collapsed) : collapsed;
    }

    /** Case-insensitive identity used to group the same merchant spelled differently. */
    public static String keyOf(String merchant) {
        return normalize(merchant).toLowerCase(Locale.ROOT);
    }

    private static String toTitleCase(String text) {
        return Arrays.stream(text.split(" "))
                .map(word -> word.isEmpty() ? word
                        : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1).toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(" "));
    }
}
