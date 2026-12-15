package com.campuscare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campuscare.domain.Priority;
import org.junit.jupiter.api.Test;

class TriageRulesTest {

    @Test
    void safetyCriticalItemsAreHigh() {
        assertEquals(Priority.HIGH, TriageRules.priorityFor("fire-safety", true));
        assertEquals(Priority.HIGH, TriageRules.priorityFor("furniture", true));
    }

    @Test
    void furnitureIsLowAndEverythingElseMedium() {
        assertEquals(Priority.LOW, TriageRules.priorityFor("furniture", false));
        assertEquals(Priority.LOW, TriageRules.priorityFor("Furniture", false));
        assertEquals(Priority.MEDIUM, TriageRules.priorityFor("lighting", false));
        assertEquals(Priority.MEDIUM, TriageRules.priorityFor("equipment", false));
    }

    @Test
    void automaticResultIsMarkedAsTriaged() {
        TriageResult r = TriageRules.automatic("fire-safety", true);
        assertEquals(Priority.HIGH, r.priority());
        assertTrue(r.aiTriaged());
    }

    @Test
    void fallbackIsMediumAndNotTriaged() {
        TriageResult r = TriageRules.fallback();
        assertEquals(Priority.MEDIUM, r.priority());
        assertFalse(r.aiTriaged());
    }
}
