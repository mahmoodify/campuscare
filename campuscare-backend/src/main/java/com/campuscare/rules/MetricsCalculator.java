package com.campuscare.rules;

import com.campuscare.domain.ReportStatus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/** FR-08: dashboard numbers. */
public final class MetricsCalculator {
    private MetricsCalculator() {}

    public static MetricsResult compute(List<ReportFact> facts, List<String> allBuildings) {
        Map<ReportStatus, Integer> byStatus = new EnumMap<>(ReportStatus.class);
        for (ReportStatus s : ReportStatus.values()) byStatus.put(s, 0);

        Map<String, Integer> open = new TreeMap<>();
        for (String b : allBuildings) open.put(b, 0);

        for (ReportFact f : facts) {
            byStatus.merge(f.status(), 1, Integer::sum);
            if (f.status() != ReportStatus.RESOLVED) open.merge(f.building(), 1, Integer::sum);
        }

        List<MetricsResult.BuildingOpen> perBuilding = new ArrayList<>();
        open.forEach((building, count) -> perBuilding.add(new MetricsResult.BuildingOpen(building, count)));
        perBuilding.sort(Comparator.comparing(MetricsResult.BuildingOpen::building));

        return new MetricsResult(
                facts.size(),
                byStatus,
                average(facts, f -> Elapsed.minutes(f.createdAt(), f.inspectedAt())),
                average(facts, f -> Elapsed.minutes(f.createdAt(), f.resolvedAt())),
                perBuilding);
    }

    /** Average of the known values, rounded to one decimal; null when there is none. */
    public static Double average(List<ReportFact> facts, Function<ReportFact, Long> minutes) {
        long sum = 0;
        int count = 0;
        for (ReportFact f : facts) {
            Long m = minutes.apply(f);
            if (m != null) {
                sum += m;
                count++;
            }
        }
        if (count == 0) return null;
        return Math.round(((double) sum / count) * 10.0) / 10.0;
    }
}
