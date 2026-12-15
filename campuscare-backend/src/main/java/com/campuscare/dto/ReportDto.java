package com.campuscare.dto;

import com.campuscare.domain.AppUser;
import com.campuscare.domain.Report;
import com.campuscare.rules.Elapsed;
import java.time.Instant;

public record ReportDto(
        String id,
        InventoryItemDto inventoryItem,
        String issueType,
        String comment,
        String status,
        String priority,
        boolean aiTriaged,
        String ownerId,
        String ownerName,
        String assignedTo,
        String assignedToName,
        Instant createdAt,
        Instant inspectedAt,
        Instant resolvedAt,
        Long minutesToInspect,
        Long minutesToResolve) {

    public static ReportDto from(Report r) {
        AppUser owner = r.getOwner();
        AppUser staff = r.getAssignedTo();
        return new ReportDto(
                String.valueOf(r.getId()),
                InventoryItemDto.from(r.getInventoryItem()),
                r.getIssueType().name(),
                r.getNote(),
                r.getStatus().name(),
                r.getPriority().name(),
                r.isAiTriaged(),
                String.valueOf(owner.getId()),
                owner.getName(),
                staff == null ? null : String.valueOf(staff.getId()),
                staff == null ? null : staff.getName(),
                r.getCreatedAt(),
                r.getInspectedAt(),
                r.getResolvedAt(),
                Elapsed.minutes(r.getCreatedAt(), r.getInspectedAt()),
                Elapsed.minutes(r.getCreatedAt(), r.getResolvedAt()));
    }
}
