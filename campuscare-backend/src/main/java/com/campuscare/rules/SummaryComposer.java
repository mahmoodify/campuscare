package com.campuscare.rules;

import com.campuscare.domain.ReportStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * FR-10 / FR-11: plain-text weekly summary built only from the numbers. It is the template used when the AI
 * service is not available, and the AI layer will use the same facts as the input for the language model.
 */
public final class SummaryComposer {
    private SummaryComposer() {}

    public static SummaryDraft compose(List<ReportFact> facts) {
        int total = facts.size();
        int resolved = (int) facts.stream().filter(f -> f.status() == ReportStatus.RESOLVED).count();
        int open = total - resolved;

        String headline = total == 0
                ? "No reports were submitted this week."
                : total + " report" + (total == 1 ? "" : "s") + " this week, " + resolved + " resolved and " + open + " still open.";

        List<String> highlights = new ArrayList<>();
        if (total == 0) {
            highlights.add("Nothing to report for this period.");
            return new SummaryDraft(headline, highlights, total, resolved, open);
        }

        Map.Entry<String, Long> topBuilding = top(facts, ReportFact::building);
        if (topBuilding != null) {
            highlights.add(topBuilding.getKey() + " had the most reports (" + topBuilding.getValue()
                    + "). Check whether the same items keep failing there.");
        }
        Map.Entry<String, Long> topCategory = top(facts, ReportFact::category);
        if (topCategory != null) {
            highlights.add("\"" + topCategory.getKey() + "\" is the most reported category (" + topCategory.getValue() + " reports).");
        }

        long hazards = facts.stream().filter(f -> f.safetyCritical() && f.status() != ReportStatus.RESOLVED).count();
        highlights.add(hazards > 0
                ? hazards + " safety-critical issue" + (hazards == 1 ? " is" : "s are") + " still open and should be handled first."
                : "No safety-critical issues are open.");

        Double avgResolve = MetricsCalculator.average(facts, f -> Elapsed.minutes(f.createdAt(), f.resolvedAt()));
        if (avgResolve != null) {
            long hours = Math.round(avgResolve / 60.0);
            highlights.add(hours < 1
                    ? "Resolved reports were fixed in under an hour on average."
                    : "Reports take about " + hours + " hour" + (hours == 1 ? "" : "s") + " to resolve on average.");
        }
        return new SummaryDraft(headline, highlights, total, resolved, open);
    }

    /** Most frequent value; on a tie the alphabetically first one, so the text is stable. */
    private static Map.Entry<String, Long> top(List<ReportFact> facts, Function<ReportFact, String> key) {
        Map<String, Long> counts = new TreeMap<>();
        for (ReportFact f : facts) counts.merge(key.apply(f), 1L, Long::sum);
        Map.Entry<String, Long> best = null;
        for (Map.Entry<String, Long> e : counts.entrySet()) {
            if (best == null || e.getValue() > best.getValue()) best = e;
        }
        return best;
    }
}
