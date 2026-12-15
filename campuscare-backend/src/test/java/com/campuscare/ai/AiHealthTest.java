package com.campuscare.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class AiHealthTest {

    /** A clock the test can move forward. */
    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-04T10:00:00Z");
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    @Test
    void staysUpBelowTheThreshold() {
        AiHealth h = new AiHealth(3, Duration.ofSeconds(60), new MutableClock());
        h.recordFailure("a");
        h.recordFailure("b");
        assertTrue(h.isUp());
        assertTrue(h.allowCall());
    }

    @Test
    void opensAfterTheThresholdAndClosesAfterTheCooldown() {
        MutableClock clock = new MutableClock();
        AiHealth h = new AiHealth(3, Duration.ofSeconds(60), clock);
        h.recordFailure("1");
        h.recordFailure("2");
        h.recordFailure("3");
        assertFalse(h.isUp());
        assertFalse(h.allowCall());
        clock.advance(Duration.ofSeconds(59));
        assertFalse(h.allowCall());
        clock.advance(Duration.ofSeconds(2));
        assertTrue(h.allowCall());
    }

    @Test
    void aFailedTrialAfterTheCooldownOpensItAgain() {
        MutableClock clock = new MutableClock();
        AiHealth h = new AiHealth(2, Duration.ofSeconds(30), clock);
        h.recordFailure("1");
        h.recordFailure("2");
        clock.advance(Duration.ofSeconds(31));
        assertTrue(h.allowCall());
        h.recordFailure("3");
        assertFalse(h.allowCall());
    }

    @Test
    void aSuccessResetsTheFailureCount() {
        AiHealth h = new AiHealth(3, Duration.ofSeconds(60), new MutableClock());
        h.recordFailure("1");
        h.recordFailure("2");
        h.recordSuccess();
        h.recordFailure("3");
        h.recordFailure("4");
        assertTrue(h.isUp());
        AiHealth.Snapshot s = h.snapshot();
        assertEquals(2, s.consecutiveFailures());
        assertEquals("4", s.lastError());
        assertNotNull(s.lastSuccess());
        assertNotNull(s.lastFailure());
    }

    @Test
    void tellsTheListenerAboutEveryOutcome() {
        AiHealth h = new AiHealth(3, Duration.ofSeconds(60), new MutableClock());
        java.util.List<Boolean> seen = new java.util.ArrayList<>();
        h.onOutcome(seen::add);
        h.recordSuccess();
        h.recordFailure("x");
        h.recordFailure("y");
        assertEquals(java.util.List.of(true, false, false), seen);
        h.onOutcome(null);   // removing the listener must not break the breaker
        h.recordFailure("z");
        assertFalse(h.isUp());
    }
}
