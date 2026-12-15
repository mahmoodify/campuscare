package com.campuscare.ai;

/**
 * Everything the AI is told about a new report. It contains no names, e-mail addresses or ids of people:
 * only the item, where it is and what the reporter wrote.
 */
public record TriageRequest(
        String itemName,
        String category,
        String building,
        String location,
        boolean safetyCritical,
        String issueType,
        String note) {}
