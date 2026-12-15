package com.campuscare.monitoring;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class TelegramSenderTest {

    private static final String TOKEN = "123456:TEST-token_abc";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static TelegramSender sender(FakeTelegram fake, Duration timeout) {
        return new TelegramSender(new TelegramSender.Settings(fake.baseUrl(), TOKEN, "-1001234", timeout), MAPPER);
    }

    @Test
    void sendsOneSendMessageRequestWithChatIdAndText() throws Exception {
        try (FakeTelegram fake = new FakeTelegram()) {
            assertTrue(sender(fake, Duration.ofSeconds(3)).send("[ALERT] CampusCare Backend is down since 14:42"));
            assertEquals(1, fake.calls());
            FakeTelegram.Received r = fake.received().get(0);
            assertEquals("/bot" + TOKEN + "/sendMessage", r.path());
            assertTrue(r.contentType().startsWith("application/json"));
            JsonNode body = MAPPER.readTree(r.body());
            assertEquals("-1001234", body.path("chat_id").asText());
            assertEquals("[ALERT] CampusCare Backend is down since 14:42", body.path("text").asText());
        }
    }

    @Test
    void aRejectionIsNotDeliveredAndNotRetried() {
        try (FakeTelegram fake = new FakeTelegram()) {
            fake.reply(401, "{\"ok\":false,\"error_code\":401,\"description\":\"Unauthorized\"}");
            assertFalse(sender(fake, Duration.ofSeconds(3)).send("x"));
            assertEquals(1, fake.calls());
        }
    }

    @Test
    void chatNotFoundIsNotRetried() {
        try (FakeTelegram fake = new FakeTelegram()) {
            fake.reply(400, "{\"ok\":false,\"error_code\":400,\"description\":\"Bad Request: chat not found\"}");
            assertFalse(sender(fake, Duration.ofSeconds(3)).send("x"));
            assertEquals(1, fake.calls());
        }
    }

    @Test
    void anOkFalseAnswerWithStatus200IsNotDelivered() {
        try (FakeTelegram fake = new FakeTelegram()) {
            fake.reply(200, "{\"ok\":false}");
            assertFalse(sender(fake, Duration.ofSeconds(3)).send("x"));
        }
    }

    @Test
    void floodControlIsRetriedOnceAfterRetryAfter() {
        try (FakeTelegram fake = new FakeTelegram()) {
            fake.reply(429, "{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests: retry after 1\",\"parameters\":{\"retry_after\":1}}");
            long start = System.currentTimeMillis();
            assertTrue(sender(fake, Duration.ofSeconds(3)).send("x"));
            long waited = System.currentTimeMillis() - start;
            assertEquals(2, fake.calls());
            assertTrue(waited >= 900);
        }
    }

    @Test
    void aServerErrorIsRetriedOnceThenGivenUp() {
        try (FakeTelegram fake = new FakeTelegram()) {
            fake.reply(502, "bad gateway").reply(502, "bad gateway");
            assertFalse(sender(fake, Duration.ofSeconds(3)).send("x"));
            assertEquals(2, fake.calls());
        }
    }

    @Test
    void aTimeoutIsNotDeliveredAndNeverThrows() {
        try (FakeTelegram fake = new FakeTelegram()) {
            fake.replyAfter(1500, 200, "{\"ok\":true}").replyAfter(1500, 200, "{\"ok\":true}");
            assertFalse(sender(fake, Duration.ofMillis(300)).send("x"));
        }
    }

    @Test
    void anUnreachableServerIsNotDeliveredAndNeverThrows() {
        TelegramSender s = new TelegramSender(
                new TelegramSender.Settings("http://127.0.0.1:1", TOKEN, "-1001234", Duration.ofSeconds(1)), MAPPER);
        assertFalse(s.send("x"));
    }

    @Test
    void aBrokenUrlNeverThrowsAndNeverLeaksTheToken() {
        TelegramSender s = new TelegramSender(
                new TelegramSender.Settings("http://bad host", TOKEN, "-1001234", Duration.ofSeconds(1)), MAPPER);
        assertFalse(s.send("x"));   // URI.create fails with a message that contains the whole URL, token included
        String scrubbed = s.scrub("Illegal character in authority: http://bad host/bot" + TOKEN + "/sendMessage");
        assertFalse(scrubbed.contains("TEST-token_abc"));
        assertTrue(scrubbed.contains("***"));
    }

    @Test
    void scrubRemovesAnyBotTokenShapedText() {
        TelegramSender s = new TelegramSender(
                new TelegramSender.Settings("http://x", TOKEN, "1", Duration.ofSeconds(1)), MAPPER);
        assertEquals("GET https://api.telegram.org/bot***/getMe failed", s.scrub("GET https://api.telegram.org/bot999:OTHER-secret/getMe failed"));
    }

    @Test
    void aTooLongTextIsCutToTheTelegramLimit() throws Exception {
        try (FakeTelegram fake = new FakeTelegram()) {
            assertTrue(sender(fake, Duration.ofSeconds(3)).send("a".repeat(5000)));
            String text = MAPPER.readTree(fake.received().get(0).body()).path("text").asText();
            assertEquals(4096, text.length());
            assertTrue(text.endsWith("..."));
        }
    }

    @Test
    void theSettingsRejectAWrongTokenWithoutRepeatingIt() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new TelegramSender.Settings("https://api.telegram.org", "bot123456:SECRET-abc", "-1", Duration.ofSeconds(1)));
        assertTrue(e.getMessage().contains("wrong format"));
        assertFalse(e.getMessage().contains("SECRET"));
        assertThrows(IllegalArgumentException.class,
                () -> new TelegramSender.Settings("https://api.telegram.org", "", "-1", Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new TelegramSender.Settings("https://api.telegram.org", TOKEN, "  ", Duration.ofSeconds(1)));
    }

    @Test
    void theSettingsTrimTheValuesAndTheTrailingSlash() {
        TelegramSender.Settings s = new TelegramSender.Settings("https://api.telegram.org/ ", " " + TOKEN + " ", " @team_alerts ", Duration.ofSeconds(1));
        assertEquals("https://api.telegram.org", s.apiBaseUrl());
        assertEquals(TOKEN, s.botToken());
        assertEquals("@team_alerts", s.chatId());
    }

    @Test
    void pacedSenderKeepsAGapBetweenMessages() {
        RecordingSender inner = new RecordingSender();
        PacedSender paced = new PacedSender(inner, Duration.ofMillis(250));
        long start = System.currentTimeMillis();
        paced.send("a");
        paced.send("b");
        paced.send("c");
        long took = System.currentTimeMillis() - start;
        assertEquals(3, inner.sent.size());
        assertTrue(took >= 450);
        assertEquals("test", paced.channel());
    }
}
