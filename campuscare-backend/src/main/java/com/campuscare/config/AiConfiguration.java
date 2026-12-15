package com.campuscare.config;

import com.campuscare.ai.AiHealth;
import com.campuscare.ai.AiSummary;
import com.campuscare.ai.AiTriage;
import com.campuscare.ai.OpenAiClient;
import com.campuscare.monitoring.Monitor;
import com.campuscare.service.AiSimulation;
import com.campuscare.service.AiSummaryWriter;
import com.campuscare.service.AiTriageService;
import com.campuscare.service.SummaryWriter;
import com.campuscare.service.TriageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Switches triage (FR-09) and weekly summaries (FR-10) from the built-in rules/template to OpenAI.
 * Active only when campuscare.ai.enabled=true (environment variable AI_ENABLED=true). The application refuses to start
 * when AI is enabled but the API key is missing, so a wrong setup is noticed at start and not at the first report.
 */
@Configuration
@ConditionalOnProperty(prefix = "campuscare.ai", name = "enabled", havingValue = "true")
public class AiConfiguration {

    private static final Logger log = LoggerFactory.getLogger(AiConfiguration.class);

    @Bean
    OpenAiClient openAiClient(ObjectMapper mapper,
                              @Value("${campuscare.ai.base-url}") String baseUrl,
                              @Value("${campuscare.ai.api-key:}") String apiKey,
                              @Value("${campuscare.ai.model}") String model,
                              @Value("${campuscare.ai.temperature:}") String temperature,
                              @Value("${campuscare.ai.reasoning-effort:}") String reasoningEffort) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "AI is enabled (AI_ENABLED=true) but OPENAI_API_KEY is not set. Set the key or set AI_ENABLED=false.");
        }
        Double temp = parseTemperature(temperature);
        String effort = reasoningEffort == null || reasoningEffort.isBlank() ? null : reasoningEffort.trim();
        log.info("AI is enabled: model={}, baseUrl={}, temperature={}, reasoningEffort={}",
                model, baseUrl, temp == null ? "(not sent)" : temp, effort == null ? "(not sent)" : effort);
        return new OpenAiClient(new OpenAiClient.Settings(baseUrl, apiKey.trim(), model.trim(), temp, effort), mapper);
    }

    @Bean
    AiTriage aiTriage(OpenAiClient client, ObjectMapper mapper, AiSimulation simulation, Clock clock, Monitor monitor,
                      @Value("${campuscare.ai.triage-timeout-seconds:8}") int timeoutSeconds,
                      @Value("${campuscare.ai.failure-threshold:3}") int threshold,
                      @Value("${campuscare.ai.cooldown-seconds:60}") int cooldownSeconds) {
        AiHealth health = new AiHealth(threshold, Duration.ofSeconds(cooldownSeconds), clock);
        health.onOutcome(ok -> monitor.onAiCall("triage", ok));
        return new AiTriage(client, health, mapper, simulation::isDown, Duration.ofSeconds(timeoutSeconds));
    }

    @Bean
    AiSummary aiSummary(OpenAiClient client, ObjectMapper mapper, Clock clock, Monitor monitor,
                        @Value("${campuscare.ai.summary-timeout-seconds:40}") int timeoutSeconds,
                        @Value("${campuscare.ai.failure-threshold:3}") int threshold,
                        @Value("${campuscare.ai.cooldown-seconds:60}") int cooldownSeconds) {
        AiHealth health = new AiHealth(threshold, Duration.ofSeconds(cooldownSeconds), clock);
        health.onOutcome(ok -> monitor.onAiCall("summary", ok));
        return new AiSummary(client, health, mapper, Duration.ofSeconds(timeoutSeconds), 1);
    }

    @Bean
    @Primary
    TriageService aiTriageService(AiTriage aiTriage) {
        return new AiTriageService(aiTriage);
    }

    @Bean
    @Primary
    SummaryWriter aiSummaryWriter(AiSummary aiSummary) {
        return new AiSummaryWriter(aiSummary);
    }

    /** "omit", "none" or an empty value = do not send a temperature (newer models may reject the parameter). */
    static Double parseTemperature(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.isEmpty() || v.equalsIgnoreCase("omit") || v.equalsIgnoreCase("none")) return null;
        try {
            return Double.valueOf(v);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("OPENAI_TEMPERATURE must be a number or \"omit\", but it is \"" + v + "\".");
        }
    }
}
