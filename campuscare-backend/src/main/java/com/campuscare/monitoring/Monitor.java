package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Monitoring and alerting (proposal section "Monitoring and Alerting"):
 * 1. an event or error happens, 2. it is captured (error handler, request filter, AI client, periodic health checks),
 * 3. a rule with a threshold detects the anomaly, 4. {@link AlertCenter} sends the alert (Telegram) and writes it to the log.
 * Plain Java: it does not depend on Spring, so the rules are tested with fake clocks and fake senders.
 */
public final class Monitor {

    private static final Logger log = LoggerFactory.getLogger(Monitor.class);

    /** The thresholds of the five rules. {@link #defaults} are the values of the project proposal. */
    public record Settings(
            int exceptionThreshold, Duration exceptionWindow,
            int healthFailures,
            double slowLimitMillis, Duration slowWindow, int slowMinRequests,
            int databaseFailures, Duration poolExhaustedFor,
            double aiMaxErrorRate, Duration aiWindow, int aiMinCalls, int aiMinFailures) {

        public static Settings defaults() {
            return new Settings(5, Duration.ofMinutes(1), 3, 3000, Duration.ofMinutes(5), 5, 3, Duration.ofSeconds(30),
                    0.10, Duration.ofMinutes(10), 3, 2);
        }
    }

    private final ExceptionRule exceptions;
    private final HealthRule health;
    private final ResponseTimeRule responseTime;
    private final DatabaseRule database;
    private final AiErrorRule aiTriage;
    private final AiErrorRule aiSummary;
    private final Metrics metrics;

    public Monitor(AlertCenter center, Clock clock, Settings s, BooleanSupplier backendHealth, BooleanSupplier databaseCheck,
                   Supplier<PoolState> pool, Metrics metrics) {
        this.exceptions = new ExceptionRule(center, clock, s.exceptionThreshold(), s.exceptionWindow());
        this.health = new HealthRule(center, clock, backendHealth, s.healthFailures());
        this.responseTime = new ResponseTimeRule(center, clock, s.slowWindow(), s.slowLimitMillis(), s.slowMinRequests());
        this.database = new DatabaseRule(center, clock, databaseCheck, pool, s.databaseFailures(), s.poolExhaustedFor());
        this.aiTriage = new AiErrorRule(center, clock, "triage", "AI Triage", s.aiWindow(), s.aiMaxErrorRate(), s.aiMinCalls(), s.aiMinFailures());
        this.aiSummary = new AiErrorRule(center, clock, "summary", "AI Summary", s.aiWindow(), s.aiMaxErrorRate(), s.aiMinCalls(), s.aiMinFailures());
        this.metrics = metrics;
    }

    /** An exception reached the error handler and became an HTTP 500. */
    public void onUnhandledException() {
        metrics.count("campuscare.server.exceptions");
        exceptions.onUnhandledException();
    }

    /** An API request finished. */
    public void onRequest(long millis) {
        responseTime.onRequest(millis);
    }

    /** A call to the AI service finished. service is "triage" or "summary". */
    public void onAiCall(String service, boolean ok) {
        metrics.count("campuscare.ai.calls", "service", service, "outcome", ok ? "ok" : "failed");
        if ("summary".equals(service)) aiSummary.onCall(ok);
        else aiTriage.onCall(ok);
    }

    /** The periodic check (every few seconds): health, database and the rules that look at time windows. */
    public void tick() {
        run("exceptions", exceptions::evaluate);
        run("health", health::check);
        run("database", database::check);
        run("response time", responseTime::check);
        run("AI triage", aiTriage::check);
        run("AI summary", aiSummary::check);
    }

    private static void run(String name, Runnable check) {
        try {
            check.run();
        } catch (RuntimeException e) {
            log.error("The {} monitoring check failed: {}", name, e.toString());
        }
    }
}
