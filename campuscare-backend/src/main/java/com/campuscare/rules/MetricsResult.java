package com.campuscare.rules;

import com.campuscare.domain.ReportStatus;
import java.util.List;
import java.util.Map;

public record MetricsResult(
        int totalReports,
        Map<ReportStatus, Integer> byStatus,
        Double averageMinutesToInspect,
        Double averageMinutesToResolve,
        List<BuildingOpen> openReportsByBuilding) {

    public record BuildingOpen(String building, int open) {}
}
