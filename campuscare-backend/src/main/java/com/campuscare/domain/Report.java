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

/** A report that an inventory item is broken or missing. */
@Entity
@Table(
        name = "reports",
        indexes = {
            @Index(name = "idx_reports_owner", columnList = "owner_id"),
            @Index(name = "idx_reports_assigned_to", columnList = "assigned_to_id"),
            @Index(name = "idx_reports_status", columnList = "status"),
            @Index(name = "idx_reports_item", columnList = "inventory_item_id")
        })
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_item_id", nullable = false)
    private InventoryItem inventoryItem;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue_type", nullable = false, length = 20)
    private IssueType issueType;

    /** Optional note from the student, 3 to 200 characters. */
    @Column(length = 200)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    /** false when triage was unavailable and the default priority was used (FR-11). */
    @Column(name = "ai_triaged", nullable = false)
    private boolean aiTriaged;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private AppUser owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_id")
    private AppUser assignedTo;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "inspected_at")
    private Instant inspectedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Report() {}

    public Report(InventoryItem inventoryItem, IssueType issueType, String note, Priority priority, boolean aiTriaged,
                  AppUser owner, AppUser assignedTo, Instant createdAt) {
        this.inventoryItem = inventoryItem;
        this.issueType = issueType;
        this.note = note;
        this.status = ReportStatus.PENDING;
        this.priority = priority;
        this.aiTriaged = aiTriaged;
        this.owner = owner;
        this.assignedTo = assignedTo;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public InventoryItem getInventoryItem() { return inventoryItem; }
    public IssueType getIssueType() { return issueType; }
    public String getNote() { return note; }
    public ReportStatus getStatus() { return status; }
    public Priority getPriority() { return priority; }
    public boolean isAiTriaged() { return aiTriaged; }
    public AppUser getOwner() { return owner; }
    public AppUser getAssignedTo() { return assignedTo; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getInspectedAt() { return inspectedAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    /** Changes what is reported (student edit). */
    public void changeDetails(InventoryItem item, IssueType type, String note) {
        this.inventoryItem = item;
        this.issueType = type;
        this.note = note;
    }

    /** Applies a new triage result and staff assignment, used when the item changes. */
    public void retriage(Priority priority, boolean aiTriaged, AppUser assignedTo) {
        this.priority = priority;
        this.aiTriaged = aiTriaged;
        this.assignedTo = assignedTo;
    }

    /** Moves the report to a new status and records the moment (FR-05, FR-06). */
    public void moveTo(ReportStatus next, Instant at) {
        this.status = next;
        if (next == ReportStatus.IN_PROGRESS) this.inspectedAt = at;
        if (next == ReportStatus.RESOLVED) this.resolvedAt = at;
    }

    /** Used by the demo data loader to create reports that are already further along. */
    public void restoreProgress(ReportStatus status, Instant inspectedAt, Instant resolvedAt) {
        this.status = status;
        this.inspectedAt = inspectedAt;
        this.resolvedAt = resolvedAt;
    }
}
