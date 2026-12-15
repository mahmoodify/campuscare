package com.campuscare.monitoring;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sends alert texts to a Telegram chat with the Bot API method sendMessage:
 * POST https://api.telegram.org/bot&lt;token&gt;/sendMessage with {"chat_id": ..., "text": ...}.
 * The answer is {"ok": true, ...} on success and {"ok": false, "description": ...} on failure.
 * <p>
 * The bot token is part of the URL, so it is the one secret that could leak into a log line or an exception message.
 * Every message that leaves this class is scrubbed, and the token is never logged. A failure never throws:
 * an alert that cannot be delivered must not break the application (it is still in the log).
 */
public final class TelegramSender implements AlertSender {

    private static final Logger log = LoggerFactory.getLogger(TelegramSender.class);

    static final int MAX_TEXT = 4096;
    private static final Pattern TOKEN_FORMAT = Pattern.compile("\\d+:[A-Za-z0-9_-]+");
    private static final Pattern TOKEN_IN_TEXT = Pattern.compile("bot\\d+:[A-Za-z0-9_-]+");

    /**
     * @param apiBaseUrl https://api.telegram.org (a different value is only for tests or a self-hosted Bot API server)
     * @param botToken   from @BotFather, looks like 123456789:AAH... (digits, a colon, letters)
     * @param chatId     number of the group/channel (negative, channels start with -100) or @channelusername
     */
    public record Settings(String apiBaseUrl, String botToken, String chatId, Duration timeout) {
        public Settings {
            if (botToken == null || botToken.isBlank()) throw new IllegalArgumentException("The Telegram bot token is empty.");
            botToken = botToken.trim();
            if (!TOKEN_FORMAT.matcher(botToken).matches()) {
                throw new IllegalArgumentException(
                        "The Telegram bot token has the wrong format. Expected digits, a colon and letters (123456789:AAH...), "
                                + "without the word \"bot\" in front and without spaces or quotes.");
            }
            if (chatId == null || chatId.isBlank()) throw new IllegalArgumentException("The Telegram chat id is empty.");
            chatId = chatId.trim();
            apiBaseUrl = apiBaseUrl.trim().replaceAll("/+$", "");
        }
    }

    private final Settings settings;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public TelegramSender(Settings settings, ObjectMapper mapper) {
        this(settings, mapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
    }

    TelegramSender(Settings settings, ObjectMapper mapper, HttpClient http) {
        this.settings = settings;
        this.mapper = mapper;
        this.http = http;
    }

    @Override
    public String channel() {
        return "telegram";
    }

    @Override
    public boolean send(String text) {
        try {
            String body = body(text);
            String failure = "";
            for (int attempt = 0; attempt < 2; attempt++) {
                Outcome outcome = post(body);
                if (outcome.delivered) return true;
                failure = outcome.problem;
                if (attempt == 0 && outcome.retryAfterMillis > 0) {
                    sleep(outcome.retryAfterMillis);
                } else {
                    break;
                }
            }
            log.warn("Telegram alert was not delivered: {}", failure);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (RuntimeException e) {
            log.warn("Telegram alert was not delivered: {}", scrub(String.valueOf(e.getMessage())));
            return false;
        }
    }

    private String body(String text) {
        String shown = text == null ? "" : text;
        if (shown.length() > MAX_TEXT) shown = shown.substring(0, MAX_TEXT - 3) + "...";
        ObjectNode node = mapper.createObjectNode();
        node.put("chat_id", settings.chatId());
        node.put("text", shown);
        return node.toString();
    }

    private record Outcome(boolean delivered, String problem, long retryAfterMillis) {}

    private Outcome post(String body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(settings.apiBaseUrl() + "/bot" + settings.botToken() + "/sendMessage"))
                .timeout(settings.timeout())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            return new Outcome(false, "timeout after " + settings.timeout().toSeconds() + " s", 1000);
        } catch (IOException e) {
            return new Outcome(false, "network error (" + e.getClass().getSimpleName() + ")", 1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(false, "interrupted", 0);
        }

        JsonNode json = parse(response.body());
        if (response.statusCode() == 200 && json != null && json.path("ok").asBoolean(false)) {
            return new Outcome(true, "", 0);
        }
        String description = json == null ? "" : json.path("description").asText("");
        String problem = "HTTP " + response.statusCode() + (description.isBlank() ? "" : " " + scrub(description));
        long retryAfter = 0;
        if (response.statusCode() == 429) {
            // flood control: Telegram says how many seconds to wait (parameters.retry_after); wait at most 10 s
            long seconds = json == null ? 1 : json.path("parameters").path("retry_after").asLong(1);
            retryAfter = Math.min(Math.max(seconds, 1), 10) * 1000;
        } else if (response.statusCode() >= 500) {
            retryAfter = 1000;
        }
        return new Outcome(false, problem, retryAfter);
    }

    private JsonNode parse(String text) {
        try {
            return mapper.readTree(text);
        } catch (IOException e) {
            return null;
        }
    }

    private static void sleep(long millis) throws InterruptedException {
        Thread.sleep(millis);
    }

    /** Removes the bot token from any text that is about to be logged. */
    String scrub(String text) {
        if (text == null) return "";
        String clean = text.replace(settings.botToken(), "***");
        return TOKEN_IN_TEXT.matcher(clean).replaceAll("bot***");
    }
}
