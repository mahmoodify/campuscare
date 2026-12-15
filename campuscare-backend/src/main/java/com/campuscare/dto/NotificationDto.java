package com.campuscare.dto;

import com.campuscare.domain.Notification;
import java.time.Instant;

public record NotificationDto(String id, String type, String title, String body, String reportId, Instant createdAt, boolean read) {

    public static NotificationDto from(Notification n) {
        return new NotificationDto(
                String.valueOf(n.getId()),
                n.getType().name(),
                n.getTitle(),
                n.getBody(),
                n.getReport() == null ? null : String.valueOf(n.getReport().getId()),
                n.getCreatedAt(),
                n.isSeen());
    }
}
