package kz.smartbudget.security;

import java.time.Duration;
import java.time.Instant;

/** Failed tries since the last success; four digits fall to 10 000 guesses, so this limit is the real protection. */
public record PinAttempts(int failedAttempts, Instant lockedUntil) {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(5);
    static final PinAttempts NONE = new PinAttempts(0, null);

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** The fifth failure locks entry and starts a fresh count for after the lock. */
    public PinAttempts afterFailure(Instant now) {
        int failed = failedAttempts + 1;
        return failed >= MAX_FAILED_ATTEMPTS ? new PinAttempts(0, now.plus(LOCK_DURATION)) : new PinAttempts(failed, null);
    }

    public int remainingAttempts() {
        return MAX_FAILED_ATTEMPTS - failedAttempts;
    }
}
