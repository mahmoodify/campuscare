package com.campuscare.monitoring;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** The five rules of the proposal, one test group each, with the exact alert texts from the proposal table. */
class MonitoringRulesTest {

    private final TestClock clock = new TestClock();
    private final RecordingSender sender = new RecordingSender();
    private final AlertCenter center = new AlertCenter(sender, clock, Runnable::run, Duration.ofMinutes(30), Metrics.NONE, ZoneId.of("Asia/Baku"));

    private final AtomicBoolean healthUp = new AtomicBoolean(true);
    private final AtomicBoolean databaseUp = new AtomicBoolean(true);
    private final AtomicReference<PoolState> pool = new AtomicReference<>(new PoolState(2, 10, 8, 0));

    private Monitor monitor() {
        return new Monitor(center, clock, Monitor.Settings.defaults(), healthUp::get, databaseUp::get, pool::get, Metrics.NONE);
    }

    private void tickEvery10Seconds(Monitor m, int times) {
        for (int i = 0; i < times; i++) {
            m.tick();
            clock.advance(Duration.ofSeconds(10));
        }
    }

    // ---- Server exceptions: 5 unhandled server exceptions within 1 minute ----

    @Test
    void fiveUnhandledExceptionsWithinAMinuteRaiseTheAlert() {
        Monitor m = monitor();
        for (int i = 0; i < 4; i++) m.onUnhandledException();
        assertEquals(0, sender.sent.size());
        m.onUnhandledException();
        assertEquals(List.of("[ALERT] CampusCare Backend: 5 unhandled exceptions in the last minute"), sender.sent);
    }

    @Test
    void exceptionsSpreadOverMoreThanAMinuteDoNotAlert() {
        Monitor m = monitor();
        for (int i = 0; i < 3; i++) m.onUnhandledException();
        clock.advance(Duration.ofSeconds(61));
        for (int i = 0; i < 3; i++) m.onUnhandledException();
        assertEquals(0, sender.sent.size());
    }

    @Test
    void moreExceptionsDuringTheSameBurstDoNotRepeatTheMessage() {
        Monitor m = monitor();
        for (int i = 0; i < 12; i++) m.onUnhandledException();
        assertEquals(1, sender.sent.size());
    }

    @Test
    void whenTheExceptionsStopAResolvedMessageIsSent() {
        Monitor m = monitor();
        for (int i = 0; i < 5; i++) m.onUnhandledException();
        clock.advance(Duration.ofSeconds(61));
        m.tick();
        assertEquals(2, sender.sent.size());
        assertTrue(sender.sent.get(1).startsWith("[RESOLVED] CampusCare Backend"));
    }

    // ---- Backend health: health check endpoint fails 3 times in a row ----

    @Test
    void threeFailedHealthChecksInARowRaiseTheAlertWithTheTimeOfTheFirstFailure() {
        Monitor m = monitor();
        healthUp.set(false);
        tickEvery10Seconds(m, 2);
        assertEquals(0, sender.sent.size());
        m.tick();   // third failure; the first failure was at 14:42
        assertEquals(List.of("[ALERT] CampusCare Backend is down since 14:42"), sender.sent);
    }

    @Test
    void failuresThatAreNotInARowDoNotAlert() {
        Monitor m = monitor();
        healthUp.set(false);
        tickEvery10Seconds(m, 2);
        healthUp.set(true);
        tickEvery10Seconds(m, 1);
        healthUp.set(false);
        tickEvery10Seconds(m, 2);
        assertEquals(0, sender.sent.size());
    }

    @Test
    void whenTheBackendIsBackAResolvedMessageNamesTheDowntime() {
        Monitor m = monitor();
        healthUp.set(false);
        tickEvery10Seconds(m, 3);
        healthUp.set(true);
        m.tick();
        assertEquals("[RESOLVED] CampusCare Backend is back up (was down since 14:42)", sender.sent.get(1));
        m.tick();
        assertEquals(2, sender.sent.size());
    }

    // ---- Response time: more than 3 seconds on average for 5 minutes ----

    @Test
    void slowResponsesOnAverageRaiseTheWarning() {
        Monitor m = monitor();
        for (int i = 0; i < 5; i++) m.onRequest(4200);
        m.tick();
        assertEquals(List.of("[WARNING] CampusCare API responses are slow (avg 4.2s)"), sender.sent);
    }

    @Test
    void oneVerySlowRequestOnAQuietSystemIsNotEnough() {
        Monitor m = monitor();
        for (int i = 0; i < 4; i++) m.onRequest(9000);
        m.tick();
        assertEquals(0, sender.sent.size());
    }

    @Test
    void theAverageCountsNotTheSlowestRequest() {
        Monitor m = monitor();
        for (int i = 0; i < 20; i++) m.onRequest(200);
        m.onRequest(20000);
        m.tick();   // average = (20 * 200 + 20000) / 21 = 1143 ms
        assertEquals(0, sender.sent.size());
    }

    @Test
    void theWarningIsResolvedWhenTheSlowRequestsLeaveTheFiveMinuteWindow() {
        Monitor m = monitor();
        for (int i = 0; i < 5; i++) m.onRequest(4200);
        m.tick();
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        for (int i = 0; i < 5; i++) m.onRequest(300);
        m.tick();
        assertEquals(2, sender.sent.size());
        assertEquals("[RESOLVED] CampusCare API response times are back to normal (avg 0.3s)", sender.sent.get(1));
    }

    // ---- Database: no free connection for 30 s, or the check fails 3 times in a row ----

    @Test
    void aPoolWithoutFreeConnectionsForThirtySecondsRaisesTheAlert() {
        Monitor m = monitor();
        pool.set(new PoolState(10, 10, 0, 4));
        m.tick();                                   // 0 s: exhausted, not long enough yet
        clock.advance(Duration.ofSeconds(29));
        m.tick();
        assertEquals(0, sender.sent.size());
        clock.advance(Duration.ofSeconds(1));
        m.tick();                                   // 30 s
        assertEquals(1, sender.sent.size());
        assertTrue(sender.sent.get(0).startsWith(
                "[ALERT] Critical: CampusCare database connection failure (pool exhausted or health check failing)"));
        assertTrue(sender.sent.get(0).contains("10 of 10 in use, 4 waiting"));
    }

    @Test
    void aPoolThatRecoversInTimeDoesNotAlert() {
        Monitor m = monitor();
        pool.set(new PoolState(10, 10, 0, 1));
        m.tick();
        clock.advance(Duration.ofSeconds(20));
        pool.set(new PoolState(9, 10, 1, 0));
        m.tick();
        clock.advance(Duration.ofSeconds(20));
        pool.set(new PoolState(10, 10, 0, 1));
        m.tick();                                   // exhausted again, the 30 s start over
        clock.advance(Duration.ofSeconds(29));
        m.tick();
        assertEquals(0, sender.sent.size());
    }

    @Test
    void threeFailedDatabaseChecksInARowRaiseTheAlert() {
        Monitor m = monitor();
        databaseUp.set(false);
        tickEvery10Seconds(m, 2);
        assertEquals(0, sender.sent.size());
        m.tick();
        assertEquals(1, sender.sent.size());
        assertTrue(sender.sent.get(0).contains("The database check failed 3 times in a row."));
    }

    @Test
    void databaseFailuresThatAreNotInARowDoNotAlert() {
        Monitor m = monitor();
        databaseUp.set(false);
        tickEvery10Seconds(m, 2);
        databaseUp.set(true);
        tickEvery10Seconds(m, 1);
        databaseUp.set(false);
        tickEvery10Seconds(m, 2);
        assertEquals(0, sender.sent.size());
    }

    @Test
    void theDatabaseAlertIsResolvedWhenTheDatabaseIsBack() {
        Monitor m = monitor();
        databaseUp.set(false);
        tickEvery10Seconds(m, 3);
        databaseUp.set(true);
        m.tick();
        assertEquals("[RESOLVED] CampusCare database connection is healthy again", sender.sent.get(1));
    }

    @Test
    void anUnknownPoolIsIgnored() {
        Monitor m = new Monitor(center, clock, Monitor.Settings.defaults(), healthUp::get, databaseUp::get, () -> null, Metrics.NONE);
        tickEvery10Seconds(m, 6);
        assertEquals(0, sender.sent.size());
        Monitor broken = new Monitor(center, clock, Monitor.Settings.defaults(), healthUp::get, databaseUp::get,
                () -> { throw new IllegalStateException("pool is closed"); }, Metrics.NONE);
        tickEvery10Seconds(broken, 6);
        assertEquals(0, sender.sent.size());
    }

    // ---- AI service: more than 10% of calls fail within 10 minutes ----

    private void aiCalls(Monitor m, String service, int ok, int failed) {
        for (int i = 0; i < ok; i++) m.onAiCall(service, true);
        for (int i = 0; i < failed; i++) m.onAiCall(service, false);
    }

    @Test
    void twelvePercentFailedCallsRaiseTheWarningWithThePercentage() {
        Monitor m = monitor();
        aiCalls(m, "triage", 22, 3);   // 3 of 25 = 12 %
        assertEquals(List.of("[WARNING] AI Triage service is failing (12% errors)"), sender.sent);
    }

    @Test
    void exactlyTenPercentIsNotMoreThanTenPercent() {
        Monitor m = monitor();
        aiCalls(m, "triage", 18, 2);   // 2 of 20 = 10 %
        assertEquals(0, sender.sent.size());
    }

    @Test
    void oneFailureAmongFewCallsIsNotAnAlert() {
        Monitor m = monitor();
        aiCalls(m, "triage", 4, 1);    // 20 %, but only one failure
        assertEquals(0, sender.sent.size());
        Monitor few = monitor();
        aiCalls(few, "summary", 0, 1); // 100 %, but one failure and two calls are below the minimum
        aiCalls(few, "summary", 1, 0);
        assertEquals(0, sender.sent.size());
    }

    @Test
    void aCompleteOutageIsReportedBeforeTheCircuitBreakerStopsTheCalls() {
        // The circuit breaker opens after 3 failures in a row, so a wrong API key or a down service
        // produces only 3 recorded calls (then the calls are skipped). That must be enough.
        Monitor m = monitor();
        aiCalls(m, "triage", 0, 3);
        assertEquals(List.of("[WARNING] AI Triage service is failing (100% errors)"), sender.sent);
    }

    @Test
    void theSummaryHasItsOwnWarningWithItsOwnName() {
        Monitor m = monitor();
        aiCalls(m, "summary", 3, 3);   // the warning is sent as soon as the rule is met: after 5 calls, 2 failed = 40 %
        assertEquals(List.of("[WARNING] AI Summary service is failing (40% errors)"), sender.sent);
        aiCalls(m, "triage", 20, 0);
        assertEquals(1, sender.sent.size());
    }

    @Test
    void theAiWarningIsResolvedWhenTheFailuresLeaveTheTenMinuteWindow() {
        Monitor m = monitor();
        aiCalls(m, "triage", 4, 4);
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        m.tick();
        assertEquals(2, sender.sent.size());
        assertEquals("[RESOLVED] AI Triage service is no longer failing (no recent calls)", sender.sent.get(1));
    }

    // ---- the monitor as a whole ----

    @Test
    void aHealthySystemSendsNothingAtAll() {
        Monitor m = monitor();
        for (int i = 0; i < 20; i++) m.onRequest(120);
        aiCalls(m, "triage", 30, 0);
        tickEvery10Seconds(m, 30);
        assertEquals(0, sender.sent.size());
    }

    @Test
    void aProbeThatThrowsCountsAsAFailureAndTheTickNeverThrows() {
        Monitor m = new Monitor(center, clock, Monitor.Settings.defaults(),
                () -> { throw new IllegalStateException("connection refused"); }, databaseUp::get, pool::get, Metrics.NONE);
        tickEvery10Seconds(m, 3);
        assertEquals(List.of("[ALERT] CampusCare Backend is down since 14:42"), sender.sent);
    }

    @Test
    void aBrokenMetricsRegistryNeverStopsTheOtherChecks() {
        Metrics broken = (name, tags) -> { throw new IllegalStateException("registry closed"); };
        Monitor m = new Monitor(center, clock, Monitor.Settings.defaults(), healthUp::get, databaseUp::get, pool::get, broken);
        healthUp.set(false);
        databaseUp.set(false);
        tickEvery10Seconds(m, 4);   // must not throw, even though raising an alert counts a metric
    }

    @Test
    void everyEventIsCountedForTheMetricsEndpoint() {
        java.util.List<String> counted = new java.util.ArrayList<>();
        Monitor m = new Monitor(center, clock, Monitor.Settings.defaults(), healthUp::get, databaseUp::get, pool::get,
                (name, tags) -> counted.add(name + ":" + String.join("/", tags)));
        m.onUnhandledException();
        m.onAiCall("triage", true);
        m.onAiCall("summary", false);
        assertEquals(List.of("campuscare.server.exceptions:", "campuscare.ai.calls:service/triage/outcome/ok",
                "campuscare.ai.calls:service/summary/outcome/failed"), counted);
    }

    @Test
    void poolStateKnowsWhenNoConnectionIsFree() {
        assertTrue(new PoolState(10, 10, 0, 0).exhausted());
        assertFalse(new PoolState(9, 10, 1, 0).exhausted());
        assertFalse(new PoolState(0, 0, 0, 0).exhausted());
    }
}
