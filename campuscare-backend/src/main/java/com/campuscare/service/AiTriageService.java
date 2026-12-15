package com.campuscare.service;

import com.campuscare.ai.AiCallException;
import com.campuscare.ai.AiTriage;
import com.campuscare.ai.TriageRequest;
import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.IssueType;
import com.campuscare.rules.TriageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** FR-09 with the language model. Created by AiConfiguration when campuscare.ai.enabled=true. */
public class AiTriageService implements TriageService {

    private static final Logger log = LoggerFactory.getLogger(AiTriageService.class);

    private final AiTriage ai;

    public AiTriageService(AiTriage ai) {
        this.ai = ai;
    }

    @Override
    public TriageResult triage(InventoryItem item, IssueType issueType, String note) {
        TriageRequest request = new TriageRequest(
                item.getName(), item.getCategory(), item.getBuilding().getName(), item.getLocation(),
                item.isSafetyCritical(), issueType.name(), note);
        try {
            AiTriage.Decision decision = ai.triage(request);
            log.info("Triage by AI: item={} priority={} reason={}", item.getId(), decision.priority(), decision.reason());
            return new TriageResult(decision.priority(), true);
        } catch (AiCallException e) {
            throw new TriageUnavailableException(e.getMessage(), e);
        }
    }

    @Override
    public boolean isAvailable() {
        return ai.isAvailable();
    }
}
