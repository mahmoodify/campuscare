package com.campuscare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campuscare.domain.ReportStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StatusWorkflowTest {

    @Test
    void movesOneStepAtATime() {
        assertEquals(Optional.of(ReportStatus.IN_PROGRESS), StatusWorkflow.next(ReportStatus.PENDING));
        assertEquals(Optional.of(ReportStatus.RESOLVED), StatusWorkflow.next(ReportStatus.IN_PROGRESS));
        assertEquals(Optional.empty(), StatusWorkflow.next(ReportStatus.RESOLVED));
    }

    @Test
    void rejectsSkippingBackwardsAndSameStatus() {
        assertTrue(StatusWorkflow.canMove(ReportStatus.PENDING, ReportStatus.IN_PROGRESS));
        assertFalse(StatusWorkflow.canMove(ReportStatus.PENDING, ReportStatus.RESOLVED));
        assertFalse(StatusWorkflow.canMove(ReportStatus.IN_PROGRESS, ReportStatus.PENDING));
        assertFalse(StatusWorkflow.canMove(ReportStatus.PENDING, ReportStatus.PENDING));
        assertFalse(StatusWorkflow.canMove(ReportStatus.RESOLVED, ReportStatus.IN_PROGRESS));
    }

    @Test
    void labelsAreReadable() {
        assertEquals("in progress", StatusWorkflow.label(ReportStatus.IN_PROGRESS));
        assertEquals("pending", StatusWorkflow.label(ReportStatus.PENDING));
    }
}
