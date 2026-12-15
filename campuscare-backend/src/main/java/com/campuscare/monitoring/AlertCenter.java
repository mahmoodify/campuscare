package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The one place where alerts leave the application.
 * <ul>
 *   <li>Every alert is written to the log (Logback), whatever the sender does.</li>
 *   <li>One message per problem: {@link #raise} sends only when the rule was quiet before, or again after the
 *       re-notify time while the problem lasts, so a long outage does not flood the chat.</li>
 *   <li>{@link #resolve} sends a "resolved" message once, when a rule that was alerting is healthy again.</li>
 *   <li>Delivery is handed to a worker thread, so a slow Telegram never slows down a student's request.</li>
 * </ul>
 */
public final class AlertCenter implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger("campuscare.alerts");

    private static final class State {
        boolean active;
        Instant lastSent = Instant.MIN;
    }

    private final AlertSender sender;
    private final Clock clock;
    private final Executor executor;
    private final ThreadPoolExecutor owned;
    private final Duration renotify;
    private final Metrics metrics;
    private final DateTimeFormatter clockTime;
    private final Map<String, State> states = new HashMap<>();

    public AlertCenter(AlertSender sender, Clock clock, Executor executor, Duration renotify, Metrics metrics, ZoneId zone) {
        this(sender, clock, executor, null, renotify, metrics, zone);
    }

    private AlertCenter(AlertSender sender, Clock clock, Executor executor, ThreadPoolExecutor owned, Duration renotify,
                        Metrics metrics, ZoneId zone) {
        this.sender = sender;
        this.clock = clock;
        this.executor = executor;
        this.owned = owned;
        this.renotify = renotify;
        this.metrics = metrics;
        this.clockTime = DateTimeFormatter.ofPattern("HH:mm").withZone(zone);
    }

    /** An alert center with its own worker thread and a queue of 50 messages (more are only logged). */
    public static AlertCenter queued(AlertSender sender, Clock clock, Duration renotify, Metrics metrics, ZoneId zone) {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(50), runnable -> {
            Thread thread = new Thread(runnable, "alert-sender");
            thread.setDaemon(true);
            return thread;
        });
        return new AlertCenter(sender, clock, pool, pool, renotify, metrics, zone);
    }

    /** Time of day for alert texts, e.g. "14:42", in the configured time zone. */
    public String time(Instant instant) {
        return clockTime.format(instant);
    }

    public String channel() {
        return sender.channel();
    }

    /** A problem exists. Sends the message if this rule was quiet, or if the re-notify time has passed. */
    public void raise(String rule, String message) {
        boolean send;
        synchronized (this) {
            State state = states.computeIfAbsent(rule, key -> new State());
            Instant now = clock.instant();
            send = !state.active || !now.isBefore(state.lastSent.plus(renotify));
            state.active = true;
            if (send) state.lastSent = now;
        }
        if (send) dispatch(rule, "raised", message);
    }

    /** The problem is gone. Sends the message once, and only if the rule was alerting. */
    public void resolve(String rule, String message) {
        boolean send;
        synchronized (this) {
            State state = states.get(rule);
            send = state != null && state.active;
            if (send) state.active = false;
        }
        if (send) dispatch(rule, "resolved", message);
    }

    public synchronized boolean isActive(String rule) {
        State state = states.get(rule);
        return state != null && state.active;
    }

    /** A plain notice that is not a problem (for example "backend started"). */
    public void notice(String message) {
        dispatch("notice", "sent", message);
    }

    /** Sends a test message now and tells whether it was delivered. Used by POST /api/v1/system/test-alert. */
    public boolean sendTest() {
        String text = "[TEST] CampusCare alert channel works (sent at " + time(clock.instant()) + ")";
        log.info(text);
        metrics.count("campuscare.alerts", "rule", "test", "outcome", "sent");
        return sender.send(text);
    }

    private void dispatch(String rule, String outcome, String message) {
        log.warn("{}", message);
        metrics.count("campuscare.alerts", "rule", rule, "outcome", outcome);
        try {
            executor.execute(() -> deliver(message));
        } catch (RejectedExecutionException e) {
            log.warn("The alert queue is full; the alert above was only written to the log.");
        }
    }

    private void deliver(String message) {
        try {
            if (!sender.send(message) && !"log".equals(sender.channel())) {
                log.warn("The alert above could not be delivered to {}; it is only in the log.", sender.channel());
            }
        } catch (RuntimeException e) {
            log.error("Sending an alert failed: {}", e.toString());
        }
    }

    @Override
    public void close() {
        if (owned != null) {
            owned.shutdown();
            try {
                owned.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
