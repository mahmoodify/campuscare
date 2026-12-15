package com.campuscare.monitoring;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock the test can move forward. Starts at 10:42 UTC = 14:42 in Baku. */
public class TestClock extends Clock {
    private Instant now = Instant.parse("2026-12-04T10:42:00Z");

    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return this; }
    @Override public Instant instant() { return now; }

    public void advance(Duration duration) { now = now.plus(duration); }
}
