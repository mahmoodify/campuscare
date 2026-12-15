package com.campuscare.monitoring;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import org.junit.jupiter.api.Test;

class AlertCenterTest {

    private final TestClock clock = new TestClock();
    private final RecordingSender sender = new RecordingSender();
    private final List<String> counted = new ArrayList<>();

    private AlertCenter center() {
        return new AlertCenter(sender, clock, Runnable::run, Duration.ofMinutes(30),
                (name, tags) -> counted.add(name + String.join(",", tags)), ZoneId.of("Asia/Baku"));
    }

    @Test
    void oneMessagePerProblemEvenWhenItIsRaisedAgain() {
        AlertCenter c = center();
        c.raise("db", "[ALERT] down");
        c.raise("db", "[ALERT] down");
        clock.advance(Duration.ofMinutes(29));
        c.raise("db", "[ALERT] down");
        assertEquals(1, sender.sent.size());
        assertTrue(c.isActive("db"));
    }

    @Test
    void aProblemThatLastsIsRepeatedAfterTheRenotifyTime() {
        AlertCenter c = center();
        c.raise("db", "[ALERT] down");
        clock.advance(Duration.ofMinutes(30));
        c.raise("db", "[ALERT] down");
        assertEquals(2, sender.sent.size());
    }

    @Test
    void differentRulesAreIndependent() {
        AlertCenter c = center();
        c.raise("db", "[ALERT] db");
        c.raise("health", "[ALERT] health");
        assertEquals(2, sender.sent.size());
    }

    @Test
    void resolveSendsOnceAndOnlyAfterARaise() {
        AlertCenter c = center();
        c.resolve("db", "[RESOLVED] never raised");
        assertEquals(0, sender.sent.size());
        c.raise("db", "[ALERT] down");
        c.resolve("db", "[RESOLVED] up");
        c.resolve("db", "[RESOLVED] up");
        assertEquals(List.of("[ALERT] down", "[RESOLVED] up"), sender.sent);
        assertFalse(c.isActive("db"));
    }

    @Test
    void aNewProblemAfterResolveIsSentAgainImmediately() {
        AlertCenter c = center();
        c.raise("db", "[ALERT] 1");
        c.resolve("db", "[RESOLVED]");
        c.raise("db", "[ALERT] 2");
        assertEquals(3, sender.sent.size());
    }

    @Test
    void aFailingSenderNeverBreaksTheCaller() {
        AlertCenter c = center();
        sender.failure = new IllegalStateException("telegram exploded");
        c.raise("db", "[ALERT] down");
        assertTrue(c.isActive("db"));
    }

    @Test
    void aFullQueueNeverBreaksTheCaller() {
        AlertCenter c = new AlertCenter(sender, clock, r -> { throw new RejectedExecutionException("full"); },
                Duration.ofMinutes(30), Metrics.NONE, ZoneId.of("UTC"));
        c.raise("db", "[ALERT] down");
        assertTrue(c.isActive("db"));
    }

    @Test
    void timeIsShownInTheConfiguredZone() {
        assertEquals("14:42", center().time(clock.instant()));   // 10:42 UTC is 14:42 in Baku
    }

    @Test
    void testAlertGoesThroughTheSenderAndReportsTheResult() {
        AlertCenter c = center();
        assertTrue(c.sendTest());
        assertTrue(sender.sent.get(0).startsWith("[TEST] CampusCare alert channel works (sent at 14:42)"));
        sender.result = false;
        assertFalse(c.sendTest());
        assertEquals("test", c.channel());
    }

    @Test
    void everyAlertIsCounted() {
        AlertCenter c = center();
        c.raise("db", "[ALERT] down");
        c.resolve("db", "[RESOLVED]");
        assertEquals(List.of("campuscare.alertsrule,db,outcome,raised", "campuscare.alertsrule,db,outcome,resolved"), counted);
    }

    @Test
    void aNoticeIsSentWithoutAnyRuleState() {
        AlertCenter c = center();
        c.notice("[INFO] started");
        c.notice("[INFO] started");
        assertEquals(2, sender.sent.size());
    }

    @Test
    void theQueuedCenterDeliversOnItsWorkerThread() throws Exception {
        AlertCenter c = AlertCenter.queued(sender, clock, Duration.ofMinutes(30), Metrics.NONE, ZoneId.of("UTC"));
        c.raise("db", "[ALERT] down");
        c.close();   // waits for the worker to finish
        assertEquals(List.of("[ALERT] down"), sender.sent);
    }
}
