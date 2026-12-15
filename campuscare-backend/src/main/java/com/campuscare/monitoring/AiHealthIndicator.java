package com.campuscare.monitoring;

import com.campuscare.ai.AiHealth;
import com.campuscare.ai.AiSummary;
import com.campuscare.ai.AiTriage;
import com.campuscare.service.AiSimulation;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.actuate.health.Status;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Shows the AI service in GET /actuator/health as the component "ai".
 * An AI problem is DEGRADED, not DOWN: the application still works (FR-11), so the load balancer or the health rule
 * must not treat it as an outage. DEGRADED is ordered between OUT_OF_SERVICE and UP and mapped to HTTP 200 in application.yml.
 */
@Component
@ConditionalOnProperty(prefix = "campuscare.ai", name = "enabled", havingValue = "true")
public class AiHealthIndicator implements HealthIndicator {

    static final Status DEGRADED = new Status("DEGRADED", "The AI service is not used right now; built-in rules and templates are used.");

    private final AiTriage triage;
    private final AiSummary summary;
    private final AiSimulation simulation;

    public AiHealthIndicator(AiTriage triage, AiSummary summary, AiSimulation simulation) {
        this.triage = triage;
        this.summary = summary;
        this.simulation = simulation;
    }

    @Override
    public Health health() {
        AiHealth.Snapshot t = triage.healthSnapshot();
        AiHealth.Snapshot s = summary.healthSnapshot();
        boolean simulated = simulation.isDown();
        boolean up = t.up() && s.up() && !simulated;
        Health.Builder builder = up ? Health.up() : Health.status(DEGRADED);
        if (simulated) builder.withDetail("simulatedOutage", true);
        builder.withDetail("triage", details(t));
        builder.withDetail("summary", details(s));
        return builder.build();
    }

    private static Map<String, Object> details(AiHealth.Snapshot snapshot) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("up", snapshot.up());
        map.put("failuresInARow", snapshot.consecutiveFailures());
        map.put("lastSuccess", snapshot.lastSuccess() == null ? null : snapshot.lastSuccess().toString());
        map.put("lastFailure", snapshot.lastFailure() == null ? null : snapshot.lastFailure().toString());
        map.put("lastError", snapshot.lastError());
        return map;
    }
}
