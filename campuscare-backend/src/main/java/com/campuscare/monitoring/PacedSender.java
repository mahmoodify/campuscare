package com.campuscare.monitoring;

import java.time.Duration;

/**
 * Keeps a minimum pause between two messages. Telegram asks bots to send at most about one message per second
 * to the same chat and 20 per minute to a group, otherwise it answers 429 (Too Many Requests).
 */
public final class PacedSender implements AlertSender {

    private final AlertSender delegate;
    private final long minGapNanos;
    private long lastSentAt;
    private boolean sentBefore;

    public PacedSender(AlertSender delegate, Duration minGap) {
        this.delegate = delegate;
        this.minGapNanos = minGap.toNanos();
    }

    @Override
    public synchronized boolean send(String text) {
        if (sentBefore && minGapNanos > 0) {
            long wait = lastSentAt + minGapNanos - System.nanoTime();
            if (wait > 0) {
                try {
                    Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        try {
            return delegate.send(text);
        } finally {
            lastSentAt = System.nanoTime();
            sentBefore = true;
        }
    }

    @Override
    public String channel() {
        return delegate.channel();
    }
}
