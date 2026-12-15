package com.campuscare.rules;

import com.campuscare.domain.ReportStatus;
import java.time.Instant;

/** The few fields of a report that metrics and summaries need, independent of the database layer. */
public record ReportFact(
        ReportStatus status,
        String building,
        String category,
        boolean safetyCritical,
        Instant createdAt,
        Instant inspectedAt,
        Instant resolvedAt) {}
