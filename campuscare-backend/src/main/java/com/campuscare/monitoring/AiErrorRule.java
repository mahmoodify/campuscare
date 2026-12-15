package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;

/**
 * "More than 10% of AI triage/summary calls fail within 10 minutes" -> [WARNING] AI Triage service is failing (12% errors)
 * <p>
 * Two small safeguards are added so that a quiet system does not raise a warning for one unlucky call:
 * at least {@code minCalls} calls and at least {@code minFailures} failures in the window.
 * Calls that were skipped (circuit breaker open, demo switch) are not calls and are not counted. Because the circuit breaker
 * stops calls after 3 failures in a row, {@code minCalls} must not be higher than 3, or a complete outage could never be reported.
 */
final class AiErrorRule {

    private final AlertCenter center;
    private final String rule;
    private final String label;
    private final SlidingWindow failed; // 1 = failed call, 0 = successful call
    private final double maxErrorRate;
    private final int minCalls;
    private final int minFailures;

    AiErrorRule(AlertCenter center, Clock clock, String key, String label, Duration window, double maxErrorRate,
                int minCalls, int minFailures) {
        this.center = center;
        this.rule = "ai-" + key;
        this.label = label;
        this.failed = new SlidingWindow(window, clock);
        this.maxErrorRate = maxErrorRate;
        this.minCalls = minCalls;
        this.minFailures = minFailures;
    }

    void onCall(boolean ok) {
        failed.record(ok ? 0 : 1);
        check();
    }

    void check() {
        int calls = failed.count();
        long failures = Math.round(failed.sum());
        double rate = calls == 0 ? 0 : (double) failures / calls;
        if (calls >= minCalls && failures >= minFailures && rate > maxErrorRate) {
            center.raise(rule, "[WARNING] " + label + " service is failing (" + Math.round(rate * 100) + "% errors)");
        } else {
            String now = calls == 0 ? "no recent calls" : Math.round(rate * 100) + "% errors";
            center.resolve(rule, "[RESOLVED] " + label + " service is no longer failing (" + now + ")");
        }
    }
}
