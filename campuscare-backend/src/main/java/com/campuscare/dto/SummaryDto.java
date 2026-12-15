package com.campuscare.dto;

import com.campuscare.domain.WeeklySummary;
import java.time.Instant;
import java.util.List;

public record SummaryDto(
        String id, Instant weekStart, Instant weekEnd, Instant generatedAt, String source, String headline,
        List<String> highlights, Totals totals) {

    public record Totals(int reports, int resolved, int open) {}

    public static SummaryDto from(WeeklySummary s) {
        return new SummaryDto(
                String.valueOf(s.getId()), s.getWeekStart(), s.getWeekEnd(), s.getGeneratedAt(), s.getSource().name(),
                s.getHeadline(), List.copyOf(s.getHighlights()),
                new Totals(s.getTotalReports(), s.getResolvedReports(), s.getOpenReports()));
    }
}
