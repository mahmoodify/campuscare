package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;

/**
 * Remembers the values recorded during the last N minutes/seconds, so rules like "5 exceptions within 1 minute"
 * or "average over 5 minutes" can be answered. Old values drop out by themselves.
 * At most {@code maxSamples} values are kept (the oldest are dropped first), so memory stays bounded under heavy traffic.
 */
public final class SlidingWindow {

    private record Sample(Instant at, double value) {}

    private final Duration window;
    private final Clock clock;
    private final int maxSamples;
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();

    public SlidingWindow(Duration window, Clock clock) {
        this(window, clock, 50_000);
    }

    public SlidingWindow(Duration window, Clock clock, int maxSamples) {
        this.window = window;
        this.clock = clock;
        this.maxSamples = maxSamples;
    }

    public synchronized void record(double value) {
        prune();
        if (samples.size() >= maxSamples) samples.removeFirst();
        samples.addLast(new Sample(clock.instant(), value));
    }

    public synchronized int count() {
        prune();
        return samples.size();
    }

    public synchronized double sum() {
        prune();
        double total = 0;
        for (Sample s : samples) total += s.value();
        return total;
    }

    /** 0 when the window is empty. */
    public synchronized double average() {
        prune();
        if (samples.isEmpty()) return 0;
        double total = 0;
        for (Sample s : samples) total += s.value();
        return total / samples.size();
    }

    private void prune() {
        Instant cutoff = clock.instant().minus(window);
        while (!samples.isEmpty() && samples.peekFirst().at().isBefore(cutoff)) samples.removeFirst();
    }
}
