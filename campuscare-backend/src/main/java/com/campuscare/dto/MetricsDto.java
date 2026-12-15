package com.campuscare.dto;

import com.campuscare.domain.ReportStatus;
import com.campuscare.rules.MetricsResult;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record MetricsDto(
        int totalReports,
        Map<String, Integer> byStatus,
        Double averageMinutesToInspect,
        Double averageMinutesToResolve,
        List<MetricsResult.BuildingOpen> openReportsByBuilding) {

    public static MetricsDto from(MetricsResult m) {
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        for (ReportStatus s : ReportStatus.values()) byStatus.put(s.name(), m.byStatus().getOrDefault(s, 0));
        return new MetricsDto(m.totalReports(), byStatus, m.averageMinutesToInspect(), m.averageMinutesToResolve(), m.openReportsByBuilding());
    }
}
