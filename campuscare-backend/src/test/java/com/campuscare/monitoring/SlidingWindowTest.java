package com.campuscare.monitoring;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class SlidingWindowTest {

    @Test
    void countsOnlyTheValuesInsideTheWindow() {
        TestClock clock = new TestClock();
        SlidingWindow w = new SlidingWindow(Duration.ofSeconds(60), clock);
        w.record(1);
        clock.advance(Duration.ofSeconds(30));
        w.record(1);
        assertEquals(2, w.count());
        clock.advance(Duration.ofSeconds(31));   // the first value is now 61 s old
        assertEquals(1, w.count());
        clock.advance(Duration.ofSeconds(30));
        assertEquals(0, w.count());
    }

    @Test
    void aValueExactlyAtTheEdgeIsStillInside() {
        TestClock clock = new TestClock();
        SlidingWindow w = new SlidingWindow(Duration.ofSeconds(60), clock);
        w.record(1);
        clock.advance(Duration.ofSeconds(60));
        assertEquals(1, w.count());
    }

    @Test
    void sumAndAverage() {
        SlidingWindow w = new SlidingWindow(Duration.ofMinutes(5), new TestClock());
        assertEquals(0.0, w.average(), 0.0001);
        w.record(2000);
        w.record(4000);
        assertEquals(6000.0, w.sum(), 0.0001);
        assertEquals(3000.0, w.average(), 0.0001);
    }

    @Test
    void keepsAtMostMaxSamplesAndDropsTheOldestFirst() {
        SlidingWindow w = new SlidingWindow(Duration.ofMinutes(5), new TestClock(), 3);
        for (int i = 1; i <= 5; i++) w.record(i);
        assertEquals(3, w.count());
        assertEquals(12.0, w.sum(), 0.0001);   // 3 + 4 + 5
    }
}
