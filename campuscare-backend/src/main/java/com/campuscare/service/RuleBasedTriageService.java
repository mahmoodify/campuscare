package com.campuscare.service;

import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.IssueType;
import com.campuscare.rules.TriageResult;
import com.campuscare.rules.TriageRules;
import org.springframework.stereotype.Service;

/** Stand-in for the AI triage until the AI layer: deterministic rules, with the demo outage switch. */
@Service
public class RuleBasedTriageService implements TriageService {

    private final AiSimulation simulation;

    public RuleBasedTriageService(AiSimulation simulation) {
        this.simulation = simulation;
    }

    @Override
    public TriageResult triage(InventoryItem item, IssueType issueType, String note) {
        if (simulation.isDown()) throw new TriageUnavailableException("Triage is switched off (simulated outage).");
        return TriageRules.automatic(item.getCategory(), item.isSafetyCritical());
    }

    @Override
    public boolean isAvailable() {
        return !simulation.isDown();
    }
}
