package com.campuscare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campuscare.domain.ReportStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class MetricsAndSummaryTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    private static ReportFact fact(ReportStatus status, String building, String category, boolean safety, int inspectedMin, int resolvedMin) {
        return new ReportFact(
                status, building, category, safety, T0,
                inspectedMin < 0 ? null : T0.plusSeconds(inspectedMin * 60L),
                resolvedMin < 0 ? null : T0.plusSeconds(resolvedMin * 60L));
    }

    @Test
    void elapsedMinutesAreRoundedAndNeverNegative() {
        assertNull(Elapsed.minutes(T0, null));
        assertEquals(1L, Elapsed.minutes(T0, T0.plusSeconds(89)).longValue());
        assertEquals(2L, Elapsed.minutes(T0, T0.plusSeconds(90)).longValue());
        assertEquals(0L, Elapsed.minutes(T0, T0.minusSeconds(500)).longValue());
        assertEquals(30L, Elapsed.minutes(T0, T0.plusSeconds(30 * 60)).longValue());
    }

    @Test
    void emptyDataGivesNullAveragesAndZeroCounts() {
        MetricsResult m = MetricsCalculator.compute(List.of(), List.of("Building A", "Building B"));
        assertEquals(0, m.totalReports());
        assertNull(m.averageMinutesToInspect());
        assertNull(m.averageMinutesToResolve());
        assertEquals(0, m.byStatus().get(ReportStatus.IN_PROGRESS).intValue());
        assertEquals(2, m.openReportsByBuilding().size());
        assertEquals(0, m.openReportsByBuilding().get(0).open());
    }

    @Test
    void computesAveragesStatusCountsAndOpenPerBuilding() {
        List<ReportFact> facts = List.of(
                fact(ReportStatus.PENDING, "Building A", "lighting", false, -1, -1),
                fact(ReportStatus.IN_PROGRESS, "Building B", "equipment", false, 30, -1),
                fact(ReportStatus.RESOLVED, "Building A", "furniture", false, 15, 135),
                fact(ReportStatus.RESOLVED, "Building C", "plumbing", false, 45, 225));

        MetricsResult m = MetricsCalculator.compute(facts, List.of("Building A", "Building B", "Building C", "Building D"));

        assertEquals(4, m.totalReports());
        assertEquals(1, m.byStatus().get(ReportStatus.PENDING).intValue());
        assertEquals(1, m.byStatus().get(ReportStatus.IN_PROGRESS).intValue());
        assertEquals(2, m.byStatus().get(ReportStatus.RESOLVED).intValue());
        assertEquals(30.0, m.averageMinutesToInspect(), 0.0001);
        assertEquals(180.0, m.averageMinutesToResolve(), 0.0001);

        assertEquals("Building A", m.openReportsByBuilding().get(0).building());
        assertEquals(1, m.openReportsByBuilding().get(0).open());
        assertEquals(1, m.openReportsByBuilding().get(1).open());
        assertEquals(0, m.openReportsByBuilding().get(2).open());
        assertEquals(0, m.openReportsByBuilding().get(3).open());
    }

    @Test
    void averageIsRoundedToOneDecimal() {
        List<ReportFact> facts = List.of(
                fact(ReportStatus.IN_PROGRESS, "A", "x", false, 10, -1),
                fact(ReportStatus.IN_PROGRESS, "A", "x", false, 10, -1),
                fact(ReportStatus.IN_PROGRESS, "A", "x", false, 11, -1));
        MetricsResult m = MetricsCalculator.compute(facts, List.of("A"));
        assertEquals(10.3, m.averageMinutesToInspect(), 0.0001);
    }

    @Test
    void summaryForAnEmptyWeek() {
        SummaryDraft d = SummaryComposer.compose(List.of());
        assertEquals("No reports were submitted this week.", d.headline());
        assertEquals(0, d.reports());
        assertEquals(1, d.highlights().size());
    }

    @Test
    void summaryDescribesTheWeek() {
        List<ReportFact> facts = List.of(
                fact(ReportStatus.PENDING, "Building A", "fire-safety", true, -1, -1),
                fact(ReportStatus.PENDING, "Building A", "lighting", false, -1, -1),
                fact(ReportStatus.RESOLVED, "Building B", "lighting", false, 30, 180));

        SummaryDraft d = SummaryComposer.compose(facts);

        assertEquals("3 reports this week, 1 resolved and 2 still open.", d.headline());
        assertEquals(3, d.reports());
        assertEquals(1, d.resolved());
        assertEquals(2, d.open());
        assertTrue(d.highlights().get(0).startsWith("Building A had the most reports (2)"));
        assertTrue(d.highlights().get(1).contains("\"lighting\""));
        assertTrue(d.highlights().get(2).startsWith("1 safety-critical issue is still open"));
        assertTrue(d.highlights().get(3).startsWith("Reports take about 3 hours"));
    }

    @Test
    void summaryWithoutOpenHazardsOrResolvedReports() {
        List<ReportFact> facts = List.of(fact(ReportStatus.PENDING, "Building A", "lighting", false, -1, -1));
        SummaryDraft d = SummaryComposer.compose(facts);
        assertEquals("1 report this week, 0 resolved and 1 still open.", d.headline());
        assertTrue(d.highlights().contains("No safety-critical issues are open."));
        assertEquals(3, d.highlights().size());
    }
}
