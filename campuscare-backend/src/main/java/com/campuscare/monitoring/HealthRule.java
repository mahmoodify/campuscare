package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Instant;
import java.util.function.BooleanSupplier;

/** "Health check endpoint fails 3 times in a row" -> [ALERT] CampusCare Backend is down since 14:42 */
final class HealthRule {

    static final String RULE = "backend-health";

    private final AlertCenter center;
    private final Clock clock;
    private final BooleanSupplier probe;
    private final int failuresInARow;

    private int failures;
    private Instant downSince;

    HealthRule(AlertCenter center, Clock clock, BooleanSupplier probe, int failuresInARow) {
        this.center = center;
        this.clock = clock;
        this.probe = probe;
        this.failuresInARow = failuresInARow;
    }

    synchronized void check() {
        boolean up;
        try {
            up = probe.getAsBoolean();
        } catch (RuntimeException e) {
            up = false;
        }
        if (up) {
            if (downSince != null) {
                center.resolve(RULE, "[RESOLVED] CampusCare Backend is back up (was down since " + center.time(downSince) + ")");
            }
            failures = 0;
            downSince = null;
            return;
        }
        if (failures == 0) downSince = clock.instant();
        failures++;
        if (failures >= failuresInARow) {
            center.raise(RULE, "[ALERT] CampusCare Backend is down since " + center.time(downSince));
        }
    }
}
