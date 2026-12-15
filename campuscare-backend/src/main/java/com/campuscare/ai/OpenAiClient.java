package com.campuscare.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Minimal client for the OpenAI Chat Completions API with Structured Outputs (response_format = json_schema, strict).
 * The model must answer with a JSON object that follows the given schema; anything else is an error.
 * It uses only the JDK HTTP client and Jackson, so it has no dependency on Spring.
 */
public class OpenAiClient {

    /**
     * @param temperature     null = do not send (some newer models reject it)
     * @param reasoningEffort null = do not send (only reasoning models accept it)
     */
    public record Settings(String baseUrl, String apiKey, String model, Double temperature, String reasoningEffort) {
        public Settings {
            if (apiKey == null || apiKey.isBlank()) throw new IllegalArgumentException("The OpenAI API key is empty.");
            if (model == null || model.isBlank()) throw new IllegalArgumentException("The OpenAI model name is empty.");
            baseUrl = baseUrl.replaceAll("/+$", "");
        }
    }

    private final Settings settings;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public OpenAiClient(Settings settings, ObjectMapper mapper) {
        this(settings, mapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
    }

    OpenAiClient(Settings settings, ObjectMapper mapper, HttpClient http) {
        this.settings = settings;
        this.mapper = mapper;
        this.http = http;
    }

    public String model() {
        return settings.model();
    }

    /**
     * Sends one chat request and returns the JSON object the model answered with.
     *
     * @param retries how many extra attempts after a retryable failure (timeout, network, 429, 5xx)
     * @throws AiCallException when the call fails or the answer cannot be used
     */
    public JsonNode chatJson(String systemPrompt, String userMessage, String schemaName, JsonNode schema,
                             int maxCompletionTokens, Duration timeout, int retries) {
        for (int attempt = 0; ; attempt++) {
            try {
                return callOnce(systemPrompt, userMessage, schemaName, schema, maxCompletionTokens, timeout);
            } catch (AiCallException e) {
                if (!e.isRetryable() || attempt >= retries) throw e;
                pause(300L * (attempt + 1));
            }
        }
    }

    private JsonNode callOnce(String systemPrompt, String userMessage, String schemaName, JsonNode schema,
                              int maxCompletionTokens, Duration timeout) {
        String requestBody = buildBody(systemPrompt, userMessage, schemaName, schema, maxCompletionTokens);
        HttpRequest request = HttpRequest.newBuilder(URI.create(settings.baseUrl() + "/chat/completions"))
                .timeout(timeout)
                .header("Authorization", "Bearer " + settings.apiKey())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new AiCallException(AiCallException.Kind.TIMEOUT, 0, "The AI service did not answer within " + timeout.toSeconds() + " seconds.", e);
        } catch (IOException e) {
            throw new AiCallException(AiCallException.Kind.NETWORK, 0, "The AI service could not be reached: " + scrub(e.getClass().getSimpleName() + " " + e.getMessage()), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiCallException(AiCallException.Kind.NETWORK, 0, "The call to the AI service was interrupted.", e);
        }

        if (response.statusCode() != 200) throw httpError(response);
        return readAnswer(response.body());
    }

    private String buildBody(String systemPrompt, String userMessage, String schemaName, JsonNode schema, int maxCompletionTokens) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", settings.model());
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", systemPrompt);
        messages.addObject().put("role", "user").put("content", userMessage);
        ObjectNode format = body.putObject("response_format");
        format.put("type", "json_schema");
        ObjectNode jsonSchema = format.putObject("json_schema");
        jsonSchema.put("name", schemaName);
        jsonSchema.put("strict", true);
        jsonSchema.set("schema", schema);
        body.put("max_completion_tokens", maxCompletionTokens);
        if (settings.temperature() != null) body.put("temperature", settings.temperature());
        if (settings.reasoningEffort() != null) body.put("reasoning_effort", settings.reasoningEffort());
        try {
            return mapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiCallException.Kind.BAD_RESPONSE, 0, "The request could not be written as JSON.", e);
        }
    }

    private JsonNode readAnswer(String responseBody) {
        JsonNode root;
        try {
            root = mapper.readTree(responseBody);
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiCallException.Kind.BAD_RESPONSE, 0, "The AI service answered with something that is not JSON.", e);
        }
        JsonNode choice = root.path("choices").path(0);
        if (choice.isMissingNode() || choice.isNull()) {
            throw new AiCallException(AiCallException.Kind.BAD_RESPONSE, "The AI answer has no choices.");
        }
        JsonNode message = choice.path("message");
        if (message.hasNonNull("refusal")) {
            throw new AiCallException(AiCallException.Kind.REFUSED, "The AI model refused to answer.");
        }
        String finishReason = choice.path("finish_reason").asText("");
        if (!"stop".equals(finishReason)) {
            throw new AiCallException(AiCallException.Kind.INCOMPLETE, "The AI answer is incomplete (finish_reason=" + scrub(finishReason) + ").");
        }
        String content = message.path("content").asText("");
        if (content.isBlank()) {
            throw new AiCallException(AiCallException.Kind.BAD_RESPONSE, "The AI answer is empty.");
        }
        try {
            return mapper.readTree(content);
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiCallException.Kind.INVALID_OUTPUT, 0, "The AI answer is not valid JSON.", e);
        }
    }

    private AiCallException httpError(HttpResponse<String> response) {
        int status = response.statusCode();
        String detail = "";
        try {
            JsonNode error = mapper.readTree(response.body()).path("error");
            String type = error.path("code").asText(error.path("type").asText(""));
            String message = error.path("message").asText("");
            detail = (type.isEmpty() ? "" : " (" + type + ")") + (message.isEmpty() ? "" : ": " + message);
        } catch (IOException | RuntimeException ignored) {
            // the body is not JSON, the status code is enough
        }
        return new AiCallException(AiCallException.Kind.HTTP_ERROR, status, scrub("The AI service returned HTTP " + status + detail), null);
    }

    /** Keeps messages short and makes sure that nothing that looks like an API key can end up in a log. */
    static String scrub(String text) {
        String cleaned = text == null ? "" : text.replaceAll("sk-[A-Za-z0-9_\\-]+", "sk-***").replaceAll("[\\r\\n]+", " ");
        return cleaned.length() > 240 ? cleaned.substring(0, 240) + "..." : cleaned;
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
