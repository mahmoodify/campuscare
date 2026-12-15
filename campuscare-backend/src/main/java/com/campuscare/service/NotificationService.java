package com.campuscare.service;

import com.campuscare.domain.AppUser;
import com.campuscare.domain.IssueType;
import com.campuscare.domain.Notification;
import com.campuscare.domain.NotificationType;
import com.campuscare.domain.Report;
import com.campuscare.domain.ReportStatus;
import com.campuscare.dto.NotificationDto;
import com.campuscare.repository.NotificationRepository;
import com.campuscare.security.CurrentUser;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-07: stores notifications (the app polls them) and sends a push message when the person has a token. */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final CurrentUser currentUser;
    private final PushService push;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, CurrentUser currentUser, PushService push, Clock clock) {
        this.notifications = notifications;
        this.currentUser = currentUser;
        this.push = push;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list() {
        AppUser user = currentUser.require();
        return notifications.findByUser_IdOrderByCreatedAtDescIdDesc(user.getId()).stream().map(NotificationDto::from).toList();
    }

    @Transactional
    public void markRead(String id) {
        AppUser user = currentUser.require();
        Long number = Ids.parse(id);
        Notification n = number == null ? null : notifications.findByIdAndUser_Id(number, user.getId()).orElse(null);
        if (n == null) throw ApiException.notFound("Notification not found.");
        n.markSeen();
    }

    @Transactional
    public void markAllRead() {
        notifications.markAllSeen(currentUser.require().getId());
    }

    /** Tells the responsible staff member about a new report. */
    @Transactional
    public void notifyNewReport(AppUser staff, Report report) {
        String verb = report.getIssueType() == IssueType.BROKEN ? "is broken" : "is missing";
        var item = report.getInventoryItem();
        String title = "New report: " + item.getName();
        String body = item.getName() + " " + verb + " in " + item.getBuilding().getName() + ", " + item.getLocation()
                + ". Priority " + report.getPriority().name() + ".";
        store(staff, NotificationType.NEW_REPORT, title, body, report);
    }

    /** Tells the student that their report moved to a new status. */
    @Transactional
    public void notifyStatusChange(Report report) {
        String title = "Report update: " + report.getInventoryItem().getName();
        String body = report.getStatus() == ReportStatus.IN_PROGRESS
                ? "Maintenance has started inspecting this issue."
                : "Your report was resolved.";
        store(report.getOwner(), NotificationType.STATUS_CHANGED, title, body, report);
    }

    @Transactional
    public void deleteForReport(Long reportId) {
        notifications.deleteByReportId(reportId);
    }

    private void store(AppUser user, NotificationType type, String title, String body, Report report) {
        notifications.save(new Notification(user, type, title, body, report, clock.instant()));
        push.send(user.getPushToken(), title, body, String.valueOf(report.getId()));
    }
}
