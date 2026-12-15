package com.campuscare.ai;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class OpenAiClientTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private OpenAiClient client(FakeOpenAi fake, Double temperature, String effort) {
        return new OpenAiClient(new OpenAiClient.Settings(fake.baseUrl() + "/", "sk-test-secret-123", "gpt-4o-mini", temperature, effort), MAPPER);
    }

    private JsonNode schema() throws Exception {
        return MAPPER.readTree("{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\"}},\"required\":[\"a\"],\"additionalProperties\":false}");
    }

    private AiCallException failure(OpenAiClient c, int retries) throws Exception {
        JsonNode schema = schema();
        return assertThrows(AiCallException.class, () -> c.chatJson("sys", "usr", "thing", schema, 100, TIMEOUT, retries));
    }

    @Test
    void sendsAStrictStructuredOutputRequestAndReturnsTheJson() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.replyContent("{\"a\":\"hello\"}");
            JsonNode result = client(fake, 0.0, "low").chatJson("be brief", "question", "thing", schema(), 123, TIMEOUT, 0);
            assertEquals("hello", result.get("a").asText());

            FakeOpenAi.Received r = fake.received().get(0);
            assertEquals("/v1/chat/completions", r.path());
            assertEquals("Bearer sk-test-secret-123", r.authorization());
            JsonNode body = MAPPER.readTree(r.body());
            assertEquals("gpt-4o-mini", body.get("model").asText());
            assertEquals("system", body.get("messages").get(0).get("role").asText());
            assertEquals("be brief", body.get("messages").get(0).get("content").asText());
            assertEquals("user", body.get("messages").get(1).get("role").asText());
            assertEquals("question", body.get("messages").get(1).get("content").asText());
            assertEquals("json_schema", body.get("response_format").get("type").asText());
            assertEquals("thing", body.get("response_format").get("json_schema").get("name").asText());
            assertTrue(body.get("response_format").get("json_schema").get("strict").asBoolean());
            assertFalse(body.get("response_format").get("json_schema").get("schema").get("additionalProperties").asBoolean());
            assertEquals(123, body.get("max_completion_tokens").asInt());
            assertEquals(0.0, body.get("temperature").asDouble(), 0.0001);
            assertEquals("low", body.get("reasoning_effort").asText());
        }
    }

    @Test
    void doesNotSendTemperatureOrReasoningEffortWhenTheyAreNotConfigured() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.replyContent("{\"a\":\"x\"}");
            client(fake, null, null).chatJson("s", "u", "thing", schema(), 50, TIMEOUT, 0);
            JsonNode body = MAPPER.readTree(fake.received().get(0).body());
            assertFalse(body.has("temperature"));
            assertFalse(body.has("reasoning_effort"));
        }
    }

    @Test
    void aRefusalIsAnError() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(200, FakeOpenAi.completion(null, "stop", "I cannot help with that."));
            assertEquals(AiCallException.Kind.REFUSED, failure(client(fake, null, null), 0).kind());
        }
    }

    @Test
    void anAnswerCutOffByTheTokenLimitIsAnError() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(200, FakeOpenAi.completion("{\"a\":\"cut", "length", null));
            assertEquals(AiCallException.Kind.INCOMPLETE, failure(client(fake, null, null), 0).kind());
        }
    }

    @Test
    void contentThatIsNotJsonIsAnError() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(200, FakeOpenAi.completion("this is not json", "stop", null));
            assertEquals(AiCallException.Kind.INVALID_OUTPUT, failure(client(fake, null, null), 0).kind());
        }
    }

    @Test
    void aBodyThatIsNotJsonAtAllIsAnError() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(200, "<html>proxy error</html>");
            assertEquals(AiCallException.Kind.BAD_RESPONSE, failure(client(fake, null, null), 0).kind());
        }
    }

    @Test
    void anAnswerWithoutChoicesIsAnError() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(200, "{\"choices\":[]}");
            assertEquals(AiCallException.Kind.BAD_RESPONSE, failure(client(fake, null, null), 0).kind());
        }
    }

    @Test
    void anHttpErrorKeepsTheStatusAndTheApiMessageButNeverTheKey() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(401, "{\"error\":{\"code\":\"invalid_api_key\",\"message\":\"Incorrect API key provided: sk-test-secret-123.\"}}");
            AiCallException e = failure(client(fake, null, null), 0);
            assertEquals(AiCallException.Kind.HTTP_ERROR, e.kind());
            assertEquals(401, e.httpStatus());
            assertTrue(e.getMessage().contains("invalid_api_key"));
            assertFalse(e.getMessage().contains("sk-test-secret-123"));
            assertFalse(e.isRetryable());
            assertEquals(1, fake.calls());
        }
    }

    @Test
    void retriesAServerErrorAndThenSucceeds() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(503, "{\"error\":{\"message\":\"overloaded\"}}").replyContent("{\"a\":\"ok\"}");
            JsonNode result = client(fake, null, null).chatJson("s", "u", "thing", schema(), 50, TIMEOUT, 1);
            assertEquals("ok", result.get("a").asText());
            assertEquals(2, fake.calls());
        }
    }

    @Test
    void retriesTooManyRequestsButStopsAfterTheLimit() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(429, "{\"error\":{\"message\":\"rate limit\"}}").reply(429, "{\"error\":{\"message\":\"rate limit\"}}")
                    .reply(429, "{\"error\":{\"message\":\"rate limit\"}}");
            AiCallException e = failure(client(fake, null, null), 1);
            assertEquals(429, e.httpStatus());
            assertEquals(2, fake.calls());
        }
    }

    @Test
    void doesNotRetryARefusalOrABadAnswer() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.reply(200, FakeOpenAi.completion("nope", "stop", null)).replyContent("{\"a\":\"never used\"}");
            failure(client(fake, null, null), 3);
            assertEquals(1, fake.calls());
        }
    }

    @Test
    void aSlowAnswerIsATimeout() throws Exception {
        try (FakeOpenAi fake = new FakeOpenAi()) {
            fake.replyAfter(1500, "{\"a\":\"late\"}");
            JsonNode schema = schema();
            OpenAiClient c = client(fake, null, null);
            AiCallException e = assertThrows(AiCallException.class,
                    () -> c.chatJson("s", "u", "thing", schema, 50, Duration.ofMillis(300), 0));
            assertEquals(AiCallException.Kind.TIMEOUT, e.kind());
            assertTrue(e.isRetryable());
        }
    }

    @Test
    void anUnreachableServerIsANetworkError() throws Exception {
        String url;
        try (FakeOpenAi fake = new FakeOpenAi()) {
            url = fake.baseUrl();
        }
        OpenAiClient c = new OpenAiClient(new OpenAiClient.Settings(url, "sk-x", "m", null, null), MAPPER);
        JsonNode schema = schema();
        AiCallException e = assertThrows(AiCallException.class, () -> c.chatJson("s", "u", "thing", schema, 50, TIMEOUT, 0));
        assertEquals(AiCallException.Kind.NETWORK, e.kind());
    }

    @Test
    void settingsRejectAnEmptyKeyOrModel() {
        assertThrows(IllegalArgumentException.class, () -> new OpenAiClient.Settings("http://x", " ", "m", null, null));
        assertThrows(IllegalArgumentException.class, () -> new OpenAiClient.Settings("http://x", "k", "", null, null));
    }

    @Test
    void scrubHidesKeysAndShortensLongText() {
        assertEquals("key sk-*** end", OpenAiClient.scrub("key sk-proj-AbC_123-xyz end"));
        assertTrue(OpenAiClient.scrub("x".repeat(1000)).length() < 300);
        assertEquals("a b", OpenAiClient.scrub("a\nb"));
    }
}
