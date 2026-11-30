package kz.smartbudget.security;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.stereotype.Service;

@Service
public class PinService {

    public sealed interface PinCheck {

        record Accepted() implements PinCheck {
        }

        record Rejected(int remainingAttempts) implements PinCheck {
        }

        record Locked(Instant until) implements PinCheck {
        }
    }

    private static final Pattern FOUR_DIGITS = Pattern.compile("\\d{4}");
    private static final int HASH_ITERATIONS = 210_000;
    private static final int HASH_BITS = 256;
    private static final int SALT_BYTES = 16;

    private final PinRepository pinRepository;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public PinService(PinRepository pinRepository, Clock clock) {
        this.pinRepository = pinRepository;
        this.clock = clock;
    }

    public static boolean isWellFormed(String pin) {
        return pin != null && FOUR_DIGITS.matcher(pin).matches();
    }

    public boolean isPinSet() {
        return pinRepository.findPin().isPresent();
    }

    /** Only for the very first PIN; afterwards {@link #changePin} demands the current one. */
    public void setFirstPin(String pin) {
        if (isPinSet()) {
            throw new IllegalStateException("A PIN is already set");
        }
        store(pin);
    }

    public PinCheck checkPin(String pin) {
        PinRepository.StoredPin stored = pinRepository.findPin()
                .orElseThrow(() -> new IllegalStateException("No PIN is set"));
        Instant now = clock.instant();
        if (stored.attempts().isLocked(now)) {
            return new PinCheck.Locked(stored.attempts().lockedUntil());
        }
        if (isWellFormed(pin) && MessageDigest.isEqual(hash(pin, stored.salt()).getBytes(), stored.hash().getBytes())) {
            if (!stored.attempts().equals(PinAttempts.NONE)) {
                pinRepository.saveAttempts(PinAttempts.NONE);
            }
            return new PinCheck.Accepted();
        }
        PinAttempts after = stored.attempts().afterFailure(now);
        pinRepository.saveAttempts(after);
        return after.isLocked(now) ? new PinCheck.Locked(after.lockedUntil())
                : new PinCheck.Rejected(after.remainingAttempts());
    }

    /** A wrong current PIN counts as a failed attempt, the same as at the lock screen. */
    public PinCheck changePin(String currentPin, String newPin) {
        PinCheck check = checkPin(currentPin);
        if (check instanceof PinCheck.Accepted) {
            store(newPin);
        }
        return check;
    }

    private void store(String pin) {
        if (!isWellFormed(pin)) {
            throw new IllegalArgumentException("PIN must be exactly four digits");
        }
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        String encodedSalt = Base64.getEncoder().encodeToString(salt);
        pinRepository.replacePin(hash(pin, encodedSalt), encodedSalt);
    }

    private static String hash(String pin, String encodedSalt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), Base64.getDecoder().decode(encodedSalt),
                    HASH_ITERATIONS, HASH_BITS);
            byte[] derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(derived);
        } catch (GeneralSecurityException missing) {
            throw new IllegalStateException("Every Java platform must provide PBKDF2WithHmacSHA256", missing);
        }
    }
}
