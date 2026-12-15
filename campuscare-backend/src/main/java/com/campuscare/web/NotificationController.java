package com.campuscare.web;

import com.campuscare.dto.ApiResponse;
import com.campuscare.dto.NotificationDto;
import com.campuscare.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Notifications", description = "In-app notifications of the signed-in user.")
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Operation(summary = "List my notifications",
            description = "The signed-in user's notifications, newest first.")
    @GetMapping
    public ApiResponse<List<NotificationDto>> list() {
        return ApiResponse.ok("Notifications retrieved successfully.", notifications.list());
    }

    @Operation(summary = "Mark all my notifications as read",
            description = "Only the notifications of the signed-in user are changed.")
    @PutMapping("/read-all")
    public ApiResponse<Void> readAll() {
        notifications.markAllRead();
        return ApiResponse.ok("All notifications marked as read.", null);
    }

    @Operation(summary = "Mark one notification as read",
            description = "404 `NOT_FOUND` for a notification that belongs to someone else.")
    @PutMapping("/{id}/read")
    public ApiResponse<Void> read(@PathVariable String id) {
        notifications.markRead(id);
        return ApiResponse.ok("Notification marked as read.", null);
    }
}
