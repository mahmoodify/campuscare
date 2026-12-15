package com.campuscare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** In-app notification (FR-07): new report for staff, status change for the student. */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_user", columnList = "user_id"))
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 400)
    private String body;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id")
    private Report report;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Column is is_read because "read" is a keyword in some SQL dialects. */
    @Column(name = "is_read", nullable = false)
    private boolean seen;

    protected Notification() {}

    public Notification(AppUser user, NotificationType type, String title, String body, Report report, Instant createdAt) {
        this.user = user;
        this.type = type;
        this.title = title;
        this.body = body;
        this.report = report;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public NotificationType getType() { return type; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Report getReport() { return report; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isSeen() { return seen; }
    public void markSeen() { this.seen = true; }
}
