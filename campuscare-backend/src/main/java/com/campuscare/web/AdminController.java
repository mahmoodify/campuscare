package com.campuscare.web;

import com.campuscare.dto.AlertTestDto;
import com.campuscare.dto.ApiResponse;
import com.campuscare.dto.MetricsDto;
import com.campuscare.dto.SummaryDto;
import com.campuscare.dto.SystemStatusDto;
import com.campuscare.monitoring.AlertCenter;
import com.campuscare.service.MetricsService;
import com.campuscare.service.SummaryService;
import com.campuscare.service.SystemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Administrator-only endpoints: dashboard numbers (FR-08), weekly summaries (FR-10) and system status (FR-11). */
@Tag(name = "Administration", description = "Administrators only: dashboard numbers, weekly summaries, system status and the alert test.")
@RestController
@RequestMapping("/api/v1")
public class AdminController {

    private final MetricsService metrics;
    private final SummaryService summaries;
    private final SystemService system;
    private final AlertCenter alerts;

    public AdminController(MetricsService metrics, SummaryService summaries, SystemService system, AlertCenter alerts) {
        this.metrics = metrics;
        this.summaries = summaries;
        this.system = system;
        this.alerts = alerts;
    }

    @Operation(summary = "Maintenance metrics (dashboard, FR-08)",
            description = "Administrators only. Totals, counts by status, average minutes to inspect and to resolve (`null` when there is no data) and open reports by building.")
    @GetMapping("/metrics/maintenance")
    public ApiResponse<MetricsDto> maintenance() {
        return ApiResponse.ok("Maintenance metrics retrieved successfully.", metrics.maintenance());
    }

    @Operation(summary = "List weekly summaries",
            description = "Administrators only. Newest first. `source` is `AI` when the language model wrote the text and `FALLBACK` when the template was used (FR-10, FR-11).")
    @GetMapping("/summaries")
    public ApiResponse<List<SummaryDto>> summaries() {
        return ApiResponse.ok("Weekly summaries retrieved successfully.", summaries.list());
    }

    @Operation(summary = "Generate a weekly summary now",
            description = "Administrators only. Summarizes the last 7 days. Answers 201 with the new summary.")
    @PostMapping("/summaries/generate")
    public ResponseEntity<ApiResponse<SummaryDto>> generate() {
        SummaryDto created = summaries.generate();
        return ResponseEntity.created(URI.create("/api/v1/summaries"))
                .body(ApiResponse.ok("Weekly summary generated successfully.", created));
    }

    @Operation(summary = "System status (FR-11)",
            description = "Administrators only. `aiTriage` is `DOWN` during an AI outage or while the circuit breaker skips the AI. The dashboard shows a warning banner then.")
    @GetMapping("/system/status")
    public ApiResponse<SystemStatusDto> status() {
        return ApiResponse.ok("System status retrieved successfully.", system.status());
    }

    /** Sends a test message through the alert channel (Telegram, or the log when Telegram is off). */
    @Operation(summary = "Send a test alert",
            description = "Administrators only. Sends a test message through the alert channel: Telegram when `TELEGRAM_ENABLED=true`, otherwise only the log. Answers which channel was used and whether it was delivered.")
    @PostMapping("/system/test-alert")
    public ApiResponse<AlertTestDto> testAlert() {
        boolean delivered = alerts.sendTest();
        String channel = alerts.channel();
        String message = "telegram".equals(channel)
                ? (delivered ? "Test alert sent to Telegram." : "The test alert could not be delivered to Telegram. Check the token, the chat id and the log.")
                : "Telegram is not enabled. The test alert was only written to the log.";
        return ApiResponse.ok(message, new AlertTestDto(channel, delivered));
    }
}
