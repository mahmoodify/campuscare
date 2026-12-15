package com.campuscare.ai;

import static org.junit.jupiter.api.Assertions.*;

import com.campuscare.domain.ReportStatus;
import com.campuscare.domain.SummarySource;
import com.campuscare.rules.ReportFact;
import com.campuscare.service.SummaryWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AiSummaryTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Instant T0 = Instant.parse("2026-12-01T08:00:00Z");

    private static ReportFact fact(ReportStatus status, String building, String category, boolean critical, int inspectedAfterMin, int resolvedAfterMin) {
        return new ReportFact(status, building, category, critical, T0,
                inspectedAfterMin < 0 ? null : T0.plusSeconds(inspectedAfterMin * 60L),
                resolvedAfterMin < 0 ? null : T0.plusSeconds(resolvedAfterMin * 60L));
    }

    /** 4 reports: 2 resolved (2 h and 4 h), 1 in progress, 1 open safety-critical. */
    private static List<ReportFact> week() {
        return List.of(
                fact(ReportStatus.RESOLVED, "Building A", "lighting", false, 30, 120),
                fact(ReportStatus.RESOLVED, "Building A", "equipment", false, 60, 240),
                fact(ReportStatus.IN_PROGRESS, "Building B", "equipment", false, 90, -1),
                fact(ReportStatus.PENDING, "Building C", "fire-safety", true, -1, -1));
    }

    private static AiSummary summary(FakeOpenAi fake, AiHealth health, int retries) {
        OpenAiClient client = new OpenAiClient(new OpenAiClient.Settings(fake.baseUrl(), "sk-test", "gpt-4o-mini", 0.0, null), MAPPER);
        return new AiSummary(client, health, MAPPER, Duration.ofSeconds(5), retries);
    }

    private static AiHealth health() {
        return new AiHealth(3, Duration.ofSeconds(60), new AiHealthTest.MutableClock());
    }

    private static final String GOOD = "{\"headline\":\"4 reports this week, 2 resolved and 2 still open.\","
            + "\"highlights\":[\"1 safety-critical report is still open and needs attention first.\","
            + "\"Building A had the most reports (2).\",\"Resolved reports took about 3 hours on average.\"]}";

    @Test
    void usesTheModelTextAndKeepsTheCountsFromTheData() {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.replyContent(GOOD);
            SummaryWriter.Written w = summary(fake, health(), 0).write(week());
            assertEquals(SummarySource.AI, w.source());
            assertEquals("4 reports this week, 2 resolved and 2 still open.", w.draft().headline());
            assertEquals(3, w.draft().highlights().size());
            assertEquals(4, w.draft().reports());
            assertEquals(2, w.draft().resolved());
            assertEquals(2, w.draft().open());
        }
    }

    @Test
    void theModelOnlyReceivesAggregatedNumbers() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.replyContent(GOOD);
            summary(fake, health(), 0).write(week());
            JsonNode body = MAPPER.readTree(fake.received().get(0).body());
            String user = body.get("messages").get(1).get("content").asText();
            JsonNode stats = MAPPER.readTree(user.substring(user.indexOf('{')));
            assertEquals(4, stats.get("totalReports").asInt());
            assertEquals(2, stats.get("resolved").asInt());
            assertEquals(2, stats.get("open").asInt());
            assertEquals(1, stats.get("openSafetyCritical").asInt());
            assertEquals(2, stats.get("byBuilding").get("Building A").asInt());
            assertEquals(1, stats.get("byCategory").get("fire-safety").asInt());
            assertEquals(1, stats.get("byStatus").get("PENDING").asInt());
            assertEquals(1.0, stats.get("averageHoursToInspect").asDouble(), 0.0001);  // (30+60+90)/3 min = 60 min
            assertEquals(3.0, stats.get("averageHoursToResolve").asDouble(), 0.0001);  // (120+240)/2 min = 180 min
            assertFalse(user.contains("note"));
            assertFalse(user.contains("email"));
        }
    }

    @Test
    void aNumberThatIsNotInTheDataRejectsTheAnswerAndTheTemplateIsUsed() {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.replyContent("{\"headline\":\"4 reports this week, 2 resolved.\","
                    + "\"highlights\":[\"Reports went up by 37 percent compared to last week.\"]}");
            SummaryWriter.Written w = summary(fake, health(), 0).write(week());
            assertEquals(SummarySource.FALLBACK, w.source());
            assertEquals("4 reports this week, 2 resolved and 2 still open.", w.draft().headline());
        }
    }

    @Test
    void aFailingServiceGivesTheTemplate() {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(500, "{}");
            SummaryWriter.Written w = summary(fake, health(), 0).write(week());
            assertEquals(SummarySource.FALLBACK, w.source());
            assertEquals(4, w.draft().reports());
            assertFalse(w.draft().highlights().isEmpty());
        }
    }

    @Test
    void retriesOnceOnAServerError() {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(503, "{}").replyContent(GOOD);
            SummaryWriter.Written w = summary(fake, health(), 1).write(week());
            assertEquals(SummarySource.AI, w.source());
            assertEquals(2, fake.calls());
        }
    }

    @Test
    void anEmptyWeekDoesNotCallTheModel() {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            SummaryWriter.Written w = summary(fake, health(), 0).write(List.of());
            assertEquals(0, fake.calls());
            assertEquals(SummarySource.FALLBACK, w.source());
            assertEquals("No reports were submitted this week.", w.draft().headline());
            assertEquals(0, w.draft().reports());
        }
    }

    @Test
    void anOpenCircuitBreakerSkipsTheModel() {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            AiHealth health = new AiHealth(1, Duration.ofSeconds(60), new AiHealthTest.MutableClock());
            health.recordFailure("earlier failure");
            SummaryWriter.Written w = summary(fake, health, 0).write(week());
            assertEquals(0, fake.calls());
            assertEquals(SummarySource.FALLBACK, w.source());
        }
    }

    @Test
    void emptyTooManyOrTooLongTextIsRejected() {
        String[] bad = {
                "{\"headline\":\"\",\"highlights\":[\"ok\"]}",
                "{\"headline\":\"fine\",\"highlights\":[]}",
                "{\"headline\":\"fine\",\"highlights\":[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\",\"g\"]}",
                "{\"headline\":\"" + "x".repeat(301) + "\",\"highlights\":[\"ok\"]}",
                "{\"headline\":\"fine\",\"highlights\":[\"" + "x".repeat(501) + "\"]}",
                "{\"headline\":\"fine\",\"highlights\":[\"\"]}",
        };
        for (String content : bad) {
            try (FakeOpenAi fake = new FakeOpenAi()) {
                fake.replyContent(content);
                assertEquals(SummarySource.FALLBACK, summary(fake, health(), 0).write(week()).source());
            }
        }
    }

    @Test
    void textWithOnlyKnownNumbersIsAccepted() {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            // 3 and 1 and 2 and 4 are all in the data; "3.0" equals 3
            fake.replyContent("{\"headline\":\"Quiet week.\",\"highlights\":[\"Resolved reports took 3.0 hours, 1 hour to inspect.\"]}");
            assertEquals(SummarySource.AI, summary(fake, health(), 0).write(week()).source());
        }
    }
}
