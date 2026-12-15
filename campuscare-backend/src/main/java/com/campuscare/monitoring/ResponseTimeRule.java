package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;

/**
 * "API requests take more than 3 seconds on average for 5 minutes" -> [WARNING] CampusCare API responses are slow (avg 4.2s)
 * <p>
 * Reading of the rule: the average duration of all API requests of the last 5 minutes is above the limit.
 * A minimum number of requests is required so that one slow request on a quiet system does not raise a warning.
 */
final class ResponseTimeRule {

    static final String RULE = "response-time";

    private final AlertCenter center;
    private final SlidingWindow durationsMillis;
    private final double limitMillis;
    private final int minRequests;

    ResponseTimeRule(AlertCenter center, Clock clock, Duration window, double limitMillis, int minRequests) {
        this.center = center;
        this.durationsMillis = new SlidingWindow(window, clock);
        this.limitMillis = limitMillis;
        this.minRequests = minRequests;
    }

    void onRequest(long millis) {
        durationsMillis.record(millis);
    }

    void check() {
        int count = durationsMillis.count();
        double average = durationsMillis.average();
        if (count >= minRequests && average > limitMillis) {
            center.raise(RULE, "[WARNING] CampusCare API responses are slow (avg " + seconds(average) + ")");
        } else {
            center.resolve(RULE, "[RESOLVED] CampusCare API response times are back to normal (avg " + seconds(average) + ")");
        }
    }

    private static String seconds(double millis) {
        return String.format(Locale.ROOT, "%.1fs", millis / 1000.0);
    }
}
