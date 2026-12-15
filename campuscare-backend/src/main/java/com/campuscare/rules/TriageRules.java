package com.campuscare.rules;

import com.campuscare.domain.Priority;

/**
 * Priority rules (FR-09). Until the AI layer is added these rules stand in for the GPT-4o-mini call:
 * safety-critical item = HIGH, furniture = LOW, everything else = MEDIUM.
 */
public final class TriageRules {
    private TriageRules() {}

    public static Priority priorityFor(String category, boolean safetyCritical) {
        if (safetyCritical) return Priority.HIGH;
        if ("furniture".equalsIgnoreCase(category)) return Priority.LOW;
        return Priority.MEDIUM;
    }

    /**
     * Safety first (FR-09): whatever the AI says, a broken or missing safety-critical item (fire equipment,
     * exits, handrails ...) is never below HIGH. The AI can only raise other items, or lower them, within MEDIUM and LOW.
     */
    public static Priority applySafetyFloor(Priority proposed, boolean safetyCritical) {
        return safetyCritical ? Priority.HIGH : proposed;
    }

    public static TriageResult automatic(String category, boolean safetyCritical) {
        return new TriageResult(priorityFor(category, safetyCritical), true);
    }

    /** FR-11: the report is still accepted, with the default priority. */
    public static TriageResult fallback() {
        return new TriageResult(Priority.MEDIUM, false);
    }
}
