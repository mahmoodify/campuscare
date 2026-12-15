package com.campuscare.service;

import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.IssueType;
import com.campuscare.rules.TriageResult;

/**
 * FR-09: decides the priority of a new report.
 * The current implementation is rule based. The AI layer adds an implementation that calls GPT-4o-mini.
 */
public interface TriageService {

    /** @throws TriageUnavailableException when no priority can be produced now; the report is then stored with the default. */
    TriageResult triage(InventoryItem item, IssueType issueType, String note);

    boolean isAvailable();
}
