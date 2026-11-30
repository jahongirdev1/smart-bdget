package kz.smartbudget.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PinAttemptsTest {

    private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");

    private static PinAttempts failTimes(int count) {
        PinAttempts attempts = PinAttempts.NONE;
        for (int index = 0; index < count; index++) {
            attempts = attempts.afterFailure(NOW);
        }
        return attempts;
    }

    @Test
    void fourFailuresLeaveOneAttempt() {
        PinAttempts attempts = failTimes(4);

        assertFalse(attempts.isLocked(NOW));
        assertEquals(1, attempts.remainingAttempts());
    }

    @Test
    void fifthFailureLocksForFiveMinutes() {
        PinAttempts attempts = failTimes(5);

        assertTrue(attempts.isLocked(NOW.plusSeconds(299)));
        assertFalse(attempts.isLocked(NOW.plusSeconds(300)));
    }

    @Test
    void afterTheLockTheCountStartsAgain() {
        PinAttempts afterLock = failTimes(5).afterFailure(NOW.plusSeconds(301));

        assertFalse(afterLock.isLocked(NOW.plusSeconds(301)));
        assertEquals(4, afterLock.remainingAttempts());
    }
}
