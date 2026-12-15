package com.campuscare.rules;

import com.campuscare.domain.ReportStatus;
import java.util.Optional;

/** FR-04: a report moves one step at a time, PENDING to IN_PROGRESS to RESOLVED. */
public final class StatusWorkflow {
    private StatusWorkflow() {}

    public static Optional<ReportStatus> next(ReportStatus status) {
        return switch (status) {
            case PENDING -> Optional.of(ReportStatus.IN_PROGRESS);
            case IN_PROGRESS -> Optional.of(ReportStatus.RESOLVED);
            case RESOLVED -> Optional.empty();
        };
    }

    public static boolean canMove(ReportStatus from, ReportStatus to) {
        return next(from).map(n -> n == to).orElse(false);
    }

    /** Lower-case wording used in error messages. */
    public static String label(ReportStatus status) {
        return switch (status) {
            case PENDING -> "pending";
            case IN_PROGRESS -> "in progress";
            case RESOLVED -> "resolved";
        };
    }
}
