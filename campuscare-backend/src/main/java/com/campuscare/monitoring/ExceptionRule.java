package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;

/** "5 unhandled server exceptions within 1 minute" -> [ALERT] CampusCare Backend: 5 unhandled exceptions in the last minute */
final class ExceptionRule {

    static final String RULE = "server-exceptions";

    private final AlertCenter center;
    private final SlidingWindow window;
    private final int threshold;
    private final String windowText;

    ExceptionRule(AlertCenter center, Clock clock, int threshold, Duration window) {
        this.center = center;
        this.window = new SlidingWindow(window, clock);
        this.threshold = threshold;
        this.windowText = window.equals(Duration.ofMinutes(1)) ? "minute" : window.toSeconds() + " seconds";
    }

    /** Called by the error handler for every unhandled exception (HTTP 500). */
    void onUnhandledException() {
        window.record(1);
        evaluate();
    }

    /** Also called by the periodic check, so the "resolved" message is sent when the exceptions stop. */
    void evaluate() {
        int count = window.count();
        if (count >= threshold) {
            center.raise(RULE, "[ALERT] CampusCare Backend: " + count + " unhandled exceptions in the last " + windowText);
        } else {
            center.resolve(RULE, "[RESOLVED] CampusCare Backend: fewer than " + threshold + " unhandled exceptions in the last " + windowText);
        }
    }
}
