package com.campuscare.service;

import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.Report;
import com.campuscare.rules.ReportFact;

final class Facts {
    private Facts() {}

    static ReportFact of(Report r) {
        InventoryItem item = r.getInventoryItem();
        return new ReportFact(
                r.getStatus(), item.getBuilding().getName(), item.getCategory(), item.isSafetyCritical(),
                r.getCreatedAt(), r.getInspectedAt(), r.getResolvedAt());
    }
}
