package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * "Connection pool has no free connections for 30 seconds, or the database health check fails 3 times in a row"
 * -> [ALERT] Critical: CampusCare database connection failure (pool exhausted or health check failing)
 * A second line names which of the two conditions was met.
 */
final class DatabaseRule {

    static final String RULE = "database";

    private final AlertCenter center;
    private final Clock clock;
    private final BooleanSupplier databaseCheck;
    private final Supplier<PoolState> pool;
    private final int failuresInARow;
    private final Duration exhaustedFor;

    private int failures;
    private Instant exhaustedSince;

    DatabaseRule(AlertCenter center, Clock clock, BooleanSupplier databaseCheck, Supplier<PoolState> pool,
                 int failuresInARow, Duration exhaustedFor) {
        this.center = center;
        this.clock = clock;
        this.databaseCheck = databaseCheck;
        this.pool = pool;
        this.failuresInARow = failuresInARow;
        this.exhaustedFor = exhaustedFor;
    }

    synchronized void check() {
        Instant now = clock.instant();

        PoolState state = null;
        try {
            state = pool.get();
        } catch (RuntimeException e) {
            // an unreadable pool is not a reason to alert
        }
        if (state != null && state.exhausted()) {
            if (exhaustedSince == null) exhaustedSince = now;
        } else if (state != null) {
            exhaustedSince = null;
        }
        boolean poolProblem = exhaustedSince != null && !now.isBefore(exhaustedSince.plus(exhaustedFor));

        boolean ok;
        try {
            ok = databaseCheck.getAsBoolean();
        } catch (RuntimeException e) {
            ok = false;
        }
        failures = ok ? 0 : failures + 1;
        boolean checkProblem = failures >= failuresInARow;

        if (poolProblem || checkProblem) {
            String cause = poolProblem
                    ? "No free connection for " + exhaustedFor.toSeconds() + " seconds or more (" + state.active() + " of " + state.max() + " in use, "
                            + state.waiting() + " waiting)."
                    : "The database check failed " + failures + " times in a row.";
            center.raise(RULE, "[ALERT] Critical: CampusCare database connection failure (pool exhausted or health check failing)\n" + cause);
        } else {
            center.resolve(RULE, "[RESOLVED] CampusCare database connection is healthy again");
        }
    }
}
