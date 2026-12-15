package com.campuscare.web;

import com.campuscare.dto.ApiResponse;
import com.campuscare.dto.ReportDto;
import com.campuscare.dto.Requests;
import com.campuscare.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Reports", description = "Reporting a problem and following it until it is resolved (FR-03 to FR-07).")
@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @Operation(summary = "List reports",
            description = "Students see their own reports, staff the reports assigned to them, administrators all of them. `sort` is `createdAt`, `-createdAt`, `priority` or `-priority` (ties: newest first). `meta` holds `total`, `page`, `perPage`.")
    @GetMapping
    public ApiResponse<List<ReportDto>> list(
            @Parameter(description = "Filter by status: PENDING, IN_PROGRESS or RESOLVED.") @RequestParam(required = false) String status,
            @Parameter(description = "Filter by priority: HIGH, MEDIUM or LOW.") @RequestParam(required = false) String priority,
            @Parameter(description = "Filter by issue type: BROKEN or MISSING.") @RequestParam(required = false) String issueType,
            @Parameter(description = "createdAt, -createdAt, priority or -priority (a leading minus means descending).") @RequestParam(required = false) String sort,
            @Parameter(description = "Page number, starting at 1.") @RequestParam(required = false) String page,
            @Parameter(description = "Items per page (default 10, at most 100).") @RequestParam(required = false) String perPage) {
        return ApiResponse.page("Reports retrieved successfully.", reports.list(status, priority, issueType, sort, page, perPage));
    }

    @Operation(summary = "Get one report",
            description = "Same visibility as the list. A report you may not see is answered with 404 `NOT_FOUND`, not 403, so ids of other people's reports are not revealed.")
    @GetMapping("/{id}")
    public ApiResponse<ReportDto> get(@PathVariable String id) {
        return ApiResponse.ok("Report retrieved successfully.", reports.get(id));
    }

    @Operation(summary = "Create a report",
            description = "Students and administrators. The priority is set automatically (AI triage; if the AI fails the report is still accepted with MEDIUM and `aiTriaged: false`, FR-11). The report is routed to the staff member of the item's building, who is notified. Answers 201 with a `Location` header. 409 `CONFLICT` if the same owner already has an open report for the same item and issue type. Unknown fields: 400 `INVALID_JSON`.")
    @PostMapping
    public ResponseEntity<ApiResponse<ReportDto>> create(@RequestBody Requests.Report request) {
        ReportDto created = reports.create(request);
        return ResponseEntity.created(URI.create("/api/v1/reports/" + created.id()))
                .body(ApiResponse.ok("Report created successfully.", created));
    }

    @Operation(summary = "Edit a report",
            description = "Students: only their own reports that are still `PENDING`. Administrators: any report. Changing the item runs triage and routing again. 409 `CONFLICT` when a student edits a report that is no longer pending.")
    @PutMapping("/{id}")
    public ApiResponse<ReportDto> update(@PathVariable String id, @RequestBody Requests.Report request) {
        return ApiResponse.ok("Report updated successfully.", reports.update(id, request));
    }

    @Operation(summary = "Withdraw a report",
            description = "Students: only their own reports that are still `PENDING`. Administrators: any report. Answers 200 with `data: null`.")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable String id) {
        reports.delete(id);
        return ApiResponse.ok("Report deleted successfully.", null);
    }

    @Operation(summary = "Move a report to the next status",
            description = "The assigned staff member or an administrator. Only the next step is allowed: `PENDING` to `IN_PROGRESS` to `RESOLVED`, otherwise 409 `CONFLICT`. Sets `inspectedAt` or `resolvedAt` and notifies the owner of the report.")
    @PutMapping("/{id}/status")
    public ApiResponse<ReportDto> updateStatus(@PathVariable String id, @RequestBody Requests.Status request) {
        return ApiResponse.ok("Report status updated successfully.", reports.updateStatus(id, request));
    }
}
