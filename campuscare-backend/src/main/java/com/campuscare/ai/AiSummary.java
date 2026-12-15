package com.campuscare.ai;

import com.campuscare.domain.ReportStatus;
import com.campuscare.domain.SummarySource;
import com.campuscare.rules.Elapsed;
import com.campuscare.rules.MetricsCalculator;
import com.campuscare.rules.NumberGuard;
import com.campuscare.rules.ReportFact;
import com.campuscare.rules.SummaryComposer;
import com.campuscare.rules.SummaryDraft;
import com.campuscare.service.SummaryWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * FR-10: the weekly summary written by the language model.
 * <ul>
 *   <li>The model only receives aggregated numbers, never single reports, notes or people.</li>
 *   <li>The counts shown with the summary (reports, resolved, open) always come from the database, not from the model.</li>
 *   <li>Every number in the model's text must occur in the data it was given ({@link NumberGuard}), otherwise it is rejected.</li>
 *   <li>If the model is unavailable or its answer is rejected, the template summary is used (FR-11, source FALLBACK).</li>
 * </ul>
 */
public class AiSummary {

    private static final Logger log = LoggerFactory.getLogger(AiSummary.class);

    static final String SCHEMA_NAME = "weekly_summary";
    static final String SYSTEM_PROMPT = """
            You write the weekly maintenance summary of a university campus for the facilities manager.
            You receive a JSON object with the numbers of the last seven days.

            Rules:
            - Use only facts and numbers from the JSON. Never invent, estimate, round differently, add up or compute new numbers, \
            and never write percentages. Write "this week", not a number of days.
            - Write in clear, plain English for a busy reader.
            - headline: one sentence, at most 25 words.
            - highlights: 3 to 5 short sentences. Mention what needs attention first (open safety-critical reports), then the buildings \
            or categories with the most reports, then how fast reports were handled if the averages are present.
            - Do not give orders to named people and do not mention the JSON.
            - Answer only with the JSON object required by the schema.""";

    private static final int MAX_TOKENS = 800;
    private static final int HEADLINE_MAX = 300;
    private static final int HIGHLIGHT_MAX = 500;
    private static final int HIGHLIGHTS_MAX = 6;

    private final OpenAiClient client;
    private final AiHealth health;
    private final ObjectMapper mapper;
    private final Duration timeout;
    private final int retries;
    private final JsonNode schema;

    public AiSummary(OpenAiClient client, AiHealth health, ObjectMapper mapper, Duration timeout, int retries) {
        this.client = client;
        this.health = health;
        this.mapper = mapper;
        this.timeout = timeout;
        this.retries = retries;
        this.schema = buildSchema();
    }

    /** State of the circuit breaker, for the health endpoint. */
    public AiHealth.Snapshot healthSnapshot() {
        return health.snapshot();
    }

    public SummaryWriter.Written write(List<ReportFact> facts) {
        SummaryDraft template = SummaryComposer.compose(facts);
        if (facts.isEmpty()) {
            // nothing to write about: the template says so and no AI call (and cost) is needed
            return new SummaryWriter.Written(template, SummarySource.FALLBACK);
        }
        if (!health.allowCall()) {
            log.warn("Weekly summary: the AI service is paused, using the template.");
            return new SummaryWriter.Written(template, SummarySource.FALLBACK);
        }
        try {
            ObjectNode stats = stats(facts);
            JsonNode answer = client.chatJson(SYSTEM_PROMPT, "Numbers of the last seven days (JSON):\n" + stats,
                    SCHEMA_NAME, schema, MAX_TOKENS, timeout, retries);
            SummaryDraft draft = validate(answer, stats, template);
            health.recordSuccess();
            return new SummaryWriter.Written(draft, SummarySource.AI);
        } catch (AiCallException e) {
            health.recordFailure(e.getMessage());
            log.warn("Weekly summary: the AI service failed ({}), using the template.", e.getMessage());
            return new SummaryWriter.Written(template, SummarySource.FALLBACK);
        }
    }

    private SummaryDraft validate(JsonNode answer, ObjectNode stats, SummaryDraft counts) {
        String headline = answer.path("headline").asText("").trim();
        if (headline.isEmpty() || headline.length() > HEADLINE_MAX) {
            throw new AiCallException(AiCallException.Kind.INVALID_OUTPUT, "The summary headline is missing or too long.");
        }
        JsonNode list = answer.path("highlights");
        if (!list.isArray() || list.isEmpty() || list.size() > HIGHLIGHTS_MAX) {
            throw new AiCallException(AiCallException.Kind.INVALID_OUTPUT, "The summary must have 1 to " + HIGHLIGHTS_MAX + " highlights.");
        }
        List<String> highlights = new ArrayList<>();
        for (JsonNode node : list) {
            String text = node.asText("").trim();
            if (text.isEmpty() || text.length() > HIGHLIGHT_MAX) {
                throw new AiCallException(AiCallException.Kind.INVALID_OUTPUT, "A summary highlight is empty or too long.");
            }
            highlights.add(text);
        }
        var allowed = NumberGuard.numbersIn(stats.toString());
        boolean known = NumberGuard.onlyKnownNumbers(headline, allowed)
                && highlights.stream().allMatch(h -> NumberGuard.onlyKnownNumbers(h, allowed));
        if (!known) {
            throw new AiCallException(AiCallException.Kind.INVALID_OUTPUT, "The summary contains a number that is not in the data.");
        }
        return new SummaryDraft(headline, highlights, counts.reports(), counts.resolved(), counts.open());
    }

    /** The aggregated numbers that are sent to the model. All of them are computed here, none by the model. */
    ObjectNode stats(List<ReportFact> facts) {
        ObjectNode root = mapper.createObjectNode();
        int resolved = (int) facts.stream().filter(f -> f.status() == ReportStatus.RESOLVED).count();
        root.put("totalReports", facts.size());
        root.put("resolved", resolved);
        root.put("open", facts.size() - resolved);
        root.put("openSafetyCritical", facts.stream().filter(f -> f.safetyCritical() && f.status() != ReportStatus.RESOLVED).count());

        ObjectNode byStatus = root.putObject("byStatus");
        for (ReportStatus s : ReportStatus.values()) byStatus.put(s.name(), facts.stream().filter(f -> f.status() == s).count());

        counts(root.putObject("byBuilding"), facts, ReportFact::building);
        counts(root.putObject("byCategory"), facts, ReportFact::category);

        Double inspect = MetricsCalculator.average(facts, f -> Elapsed.minutes(f.createdAt(), f.inspectedAt()));
        Double resolve = MetricsCalculator.average(facts, f -> Elapsed.minutes(f.createdAt(), f.resolvedAt()));
        putHours(root, "averageHoursToInspect", inspect);
        putHours(root, "averageHoursToResolve", resolve);
        return root;
    }

    private static void counts(ObjectNode target, List<ReportFact> facts, Function<ReportFact, String> key) {
        Map<String, Long> counts = new TreeMap<>();
        for (ReportFact f : facts) counts.merge(key.apply(f), 1L, Long::sum);
        counts.forEach(target::put);
    }

    private static void putHours(ObjectNode root, String name, Double minutes) {
        if (minutes == null) root.putNull(name);
        else root.put(name, Math.round(minutes / 60.0 * 10.0) / 10.0);
    }

    private JsonNode buildSchema() {
        ObjectNode root = mapper.createObjectNode();
        root.put("type", "object");
        ObjectNode props = root.putObject("properties");
        props.putObject("headline").put("type", "string");
        ObjectNode highlights = props.putObject("highlights");
        highlights.put("type", "array");
        highlights.putObject("items").put("type", "string");
        root.putArray("required").add("headline").add("highlights");
        root.put("additionalProperties", false);
        return root;
    }
}
