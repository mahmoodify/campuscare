package com.campuscare.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** FR-10: weekly summary for administrators. */
@Entity
@Table(name = "weekly_summaries")
public class WeeklySummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "week_start", nullable = false)
    private Instant weekStart;

    @Column(name = "week_end", nullable = false)
    private Instant weekEnd;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SummarySource source;

    @Column(nullable = false, length = 300)
    private String headline;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "weekly_summary_highlights", joinColumns = @JoinColumn(name = "summary_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "line", nullable = false, length = 500)
    private List<String> highlights = new ArrayList<>();

    @Column(name = "total_reports", nullable = false)
    private int totalReports;

    @Column(name = "resolved_reports", nullable = false)
    private int resolvedReports;

    @Column(name = "open_reports", nullable = false)
    private int openReports;

    protected WeeklySummary() {}

    public WeeklySummary(Instant weekStart, Instant weekEnd, Instant generatedAt, SummarySource source, String headline,
                         List<String> highlights, int totalReports, int resolvedReports, int openReports) {
        this.weekStart = weekStart;
        this.weekEnd = weekEnd;
        this.generatedAt = generatedAt;
        this.source = source;
        this.headline = headline;
        this.highlights = new ArrayList<>(highlights);
        this.totalReports = totalReports;
        this.resolvedReports = resolvedReports;
        this.openReports = openReports;
    }

    public Long getId() { return id; }
    public Instant getWeekStart() { return weekStart; }
    public Instant getWeekEnd() { return weekEnd; }
    public Instant getGeneratedAt() { return generatedAt; }
    public SummarySource getSource() { return source; }
    public String getHeadline() { return headline; }
    public List<String> getHighlights() { return highlights; }
    public int getTotalReports() { return totalReports; }
    public int getResolvedReports() { return resolvedReports; }
    public int getOpenReports() { return openReports; }
}
