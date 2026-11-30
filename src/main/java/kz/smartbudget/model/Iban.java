package kz.smartbudget.model;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Kazakhstan IBAN; {@link #toString()} is masked so logs and pages never leak the full number. */
public record Iban(String value) {

    private static final Pattern FORMAT = Pattern.compile("KZ\\d{2}[0-9A-Z]{16}");
    private static final BigInteger MODULUS = BigInteger.valueOf(97);

    public Iban {
        value = value == null ? "" : value.replace(" ", "").toUpperCase(Locale.ROOT);
        if (!FORMAT.matcher(value).matches() || !hasValidChecksum(value)) {
            throw new IllegalArgumentException("Invalid Kazakhstan IBAN");
        }
    }

    /** Builds an IBAN from the 16-character basic bank account number, computing the check digits. */
    public static Iban fromBban(String bban) {
        int checkDigits = 98 - remainderOf(bban + "KZ00");
        return new Iban("KZ%02d%s".formatted(checkDigits, bban));
    }

    public String masked() {
        return value.substring(0, 4) + "****" + value.substring(value.length() - 4);
    }

    /** Stable 12-hex-digit id for URLs and form values, where the full number must not appear. */
    public String fingerprint() {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest, 0, 6);
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("Every Java platform must provide SHA-256", missing);
        }
    }

    @Override
    public String toString() {
        return masked();
    }

    private static boolean hasValidChecksum(String iban) {
        return remainderOf(iban.substring(4) + iban.substring(0, 4)) == 1;
    }

    private static int remainderOf(String rearranged) {
        String digits = rearranged.chars()
                .mapToObj(character -> Integer.toString(Character.digit(character, 36)))
                .collect(Collectors.joining());
        return new BigInteger(digits).mod(MODULUS).intValue();
    }
}
