package com.campuscare.ai;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Consumer;

/**
 * A small circuit breaker. After a number of failures in a row the AI service is treated as DOWN for a cooldown:
 * reports are then accepted at once with the default priority (FR-11) instead of every student waiting for a timeout.
 * After the cooldown the next call is a trial: if it works the service is UP again, if not the cooldown starts again.
 */
public class AiHealth {

    public record Snapshot(boolean up, int consecutiveFailures, Instant lastSuccess, Instant lastFailure, String lastError) {}

    private final int failureThreshold;
    private final Duration cooldown;
    private final Clock clock;

    private int consecutiveFailures;
    private Instant openUntil;
    private Instant lastSuccess;
    private Instant lastFailure;
    private String lastError;
    private volatile Consumer<Boolean> outcomeListener = ok -> {};

    public AiHealth(int failureThreshold, Duration cooldown, Clock clock) {
        this.failureThreshold = failureThreshold;
        this.cooldown = cooldown;
        this.clock = clock;
    }

    /** Told about every finished call (true = worked, false = failed). Used by the monitoring layer for the error-rate alert. */
    public void onOutcome(Consumer<Boolean> listener) {
        this.outcomeListener = listener == null ? ok -> {} : listener;
    }

    /** false while the breaker is open (the service is skipped). */
    public synchronized boolean allowCall() {
        return openUntil == null || !clock.instant().isBefore(openUntil);
    }

    public synchronized boolean isUp() {
        return allowCall();
    }

    public synchronized void recordSuccess() {
        consecutiveFailures = 0;
        openUntil = null;
        lastSuccess = clock.instant();
        outcomeListener.accept(true);
    }

    public synchronized void recordFailure(String error) {
        consecutiveFailures++;
        lastFailure = clock.instant();
        lastError = error;
        if (consecutiveFailures >= failureThreshold) openUntil = clock.instant().plus(cooldown);
        outcomeListener.accept(false);
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(allowCall(), consecutiveFailures, lastSuccess, lastFailure, lastError);
    }
}
