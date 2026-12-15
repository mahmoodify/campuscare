package com.campuscare.rules;

import com.campuscare.domain.Priority;

/** Outcome of triage. aiTriaged is false when the default was used because triage was unavailable (FR-11). */
public record TriageResult(Priority priority, boolean aiTriaged) {}
