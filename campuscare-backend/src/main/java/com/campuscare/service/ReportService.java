package com.campuscare.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campuscare.domain.AppUser;
import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.IssueType;
import com.campuscare.domain.Priority;
import com.campuscare.domain.Report;
import com.campuscare.domain.ReportStatus;
import com.campuscare.domain.Role;
import com.campuscare.dto.FieldIssue;
import com.campuscare.dto.ReportDto;
import com.campuscare.dto.Requests;
import com.campuscare.repository.InventoryItemRepository;
import com.campuscare.repository.ReportRepository;
import com.campuscare.repository.UserRepository;
import com.campuscare.rules.PageSlice;
import com.campuscare.rules.Paging;
import com.campuscare.rules.ReportOrdering;
import com.campuscare.rules.StatusWorkflow;
import com.campuscare.rules.TriageResult;
import com.campuscare.rules.TriageRules;
import com.campuscare.security.CurrentUser;

import jakarta.persistence.criteria.Predicate;

/** The core of the app: FR-01 to FR-06, FR-09 and FR-11. */
@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    static final int NOTE_MIN = 3;
    static final int NOTE_MAX = 200;

    private final ReportRepository reports;
    private final InventoryItemRepository items;
    private final UserRepository users;
    private final NotificationService notifications;
    private final TriageService triage;
    private final CurrentUser currentUser;
    private final Clock clock;

    public ReportService(ReportRepository reports, InventoryItemRepository items, UserRepository users,
                         NotificationService notifications, TriageService triage, CurrentUser currentUser, Clock clock) {
        this.reports = reports;
        this.items = items;
        this.users = users;
        this.notifications = notifications;
        this.triage = triage;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ read

    /** Students see their own reports, staff the reports assigned to them, administrators all of them. */
    @Transactional(readOnly = true)
    public PageSlice<ReportDto> list(String status, String priority, String issueType, String sort, String page, String perPage) {
        AppUser user = currentUser.require();
        ReportStatus statusFilter = Params.enumValue(ReportStatus.class, "status", status);
        Priority priorityFilter = Params.enumValue(Priority.class, "priority", priority);
        IssueType issueFilter = Params.enumValue(IssueType.class, "issueType", issueType);
        if (!ReportOrdering.isValid(sort)) {
            throw ApiException.validation("sort", "The value of sort must be one of: createdAt, -createdAt, priority, -priority.");
        }
        Integer pageNumber = Params.integer("page", page);
        Integer pageSize = Params.integer("perPage", perPage);

        List<Report> found = new ArrayList<>(reports.findAll(filter(user, statusFilter, priorityFilter, issueFilter)));
        Comparator<Report> order = ReportOrdering.comparator(sort, Report::getPriority, Report::getCreatedAt);
        found.sort(order);

        PageSlice<Report> slice = Paging.slice(found, pageNumber, pageSize);
        return new PageSlice<>(slice.items().stream().map(ReportDto::from).toList(), slice.total(), slice.page(), slice.perPage());
    }

    @Transactional(readOnly = true)
    public ReportDto get(String id) {
        AppUser user = currentUser.require();
        return ReportDto.from(findVisible(user, id));
    }

    // ------------------------------------------------------------------ create, edit, delete

    @Transactional
    public ReportDto create(Requests.Report request) {
        AppUser user = currentUser.requireAnyRole(Role.STUDENT, Role.ADMIN);
        Valid input = validate(request);

        Optional<Report> duplicate = reports.findFirstByOwner_IdAndInventoryItem_IdAndIssueTypeAndStatusNot(
                user.getId(), input.item().getId(), input.type(), ReportStatus.RESOLVED);
        if (duplicate.isPresent()) {
            throw ApiException.conflict("You already have an open report for this item (report " + duplicate.get().getId() + ").");
        }

        TriageResult result = runTriage(input);
        AppUser staff = routeTo(input.item());
        Report report = reports.save(new Report(
                input.item(), input.type(), input.note(), result.priority(), result.aiTriaged(), user, staff, clock.instant()));

        if (staff != null) notifications.notifyNewReport(staff, report);
        for (AppUser admin : users.findByRole(Role.ADMIN)) {
            if (!admin.getId().equals(user.getId())) {
                notifications.notifyNewReport(admin, report);
            }
        }
        return ReportDto.from(report);
    }

    @Transactional
    public ReportDto update(String id, Requests.Report request) {
        AppUser user = currentUser.requireAnyRole(Role.STUDENT, Role.ADMIN);
        Report report = findVisible(user, id);
        if (user.getRole() == Role.STUDENT && report.getStatus() != ReportStatus.PENDING) {
            throw ApiException.conflict("Only reports that are still pending can be edited.");
        }
        Valid input = validate(request);

        reports.findFirstByOwner_IdAndInventoryItem_IdAndIssueTypeAndStatusNot(
                        report.getOwner().getId(), input.item().getId(), input.type(), ReportStatus.RESOLVED)
                .filter(other -> !other.getId().equals(report.getId()))
                .ifPresent(other -> {
                    throw ApiException.conflict("There is already an open report for this item (report " + other.getId() + ").");
                });

        boolean itemChanged = !input.item().getId().equals(report.getInventoryItem().getId());
        report.changeDetails(input.item(), input.type(), input.note());
        if (itemChanged) {
            TriageResult result = runTriage(input);
            AppUser staff = routeTo(input.item());
            Long previousStaff = report.getAssignedTo() == null ? null : report.getAssignedTo().getId();
            report.retriage(result.priority(), result.aiTriaged(), staff);
            if (staff != null && !staff.getId().equals(previousStaff)) notifications.notifyNewReport(staff, report);
        }
        return ReportDto.from(report);
    }

    @Transactional
    public void delete(String id) {
        AppUser user = currentUser.requireAnyRole(Role.STUDENT, Role.ADMIN);
        Report report = findVisible(user, id);
        if (user.getRole() == Role.STUDENT && report.getStatus() != ReportStatus.PENDING) {
            throw ApiException.conflict("Only reports that are still pending can be withdrawn.");
        }
        notifications.deleteForReport(report.getId());
        reports.delete(report);
    }

    // ------------------------------------------------------------------ status workflow

    /** FR-04, FR-05, FR-06: staff move a report forward one step; the time of the step is recorded. */
    @Transactional
    public ReportDto updateStatus(String id, Requests.Status request) {
        AppUser user = currentUser.requireAnyRole(Role.STAFF, Role.ADMIN);
        Report report = findVisible(user, id);

        ReportStatus next = Params.enumValue(ReportStatus.class, "status", request == null ? null : request.status());
        if (next == null) throw ApiException.validation("status", "Choose the new status.");
        if (!StatusWorkflow.canMove(report.getStatus(), next)) {
            throw ApiException.conflict("A " + StatusWorkflow.label(report.getStatus()) + " report cannot move to " + StatusWorkflow.label(next) + ".");
        }
        report.moveTo(next, clock.instant());
        notifications.notifyStatusChange(report);
        return ReportDto.from(report);
    }

    // ------------------------------------------------------------------ helpers

    private Specification<Report> filter(AppUser user, ReportStatus status, Priority priority, IssueType issueType) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (user.getRole() == Role.STUDENT) all.add(cb.equal(root.get("owner").get("id"), user.getId()));
            if (user.getRole() == Role.STAFF) all.add(cb.equal(root.get("assignedTo").get("id"), user.getId()));
            if (status != null) all.add(cb.equal(root.get("status"), status));
            if (priority != null) all.add(cb.equal(root.get("priority"), priority));
            if (issueType != null) all.add(cb.equal(root.get("issueType"), issueType));
            return cb.and(all.toArray(new Predicate[0]));
        };
    }

    /** Same answer for "does not exist" and "belongs to someone else", so ids cannot be probed. */
    private Report findVisible(AppUser user, String rawId) {
        Long id = Ids.parse(rawId);
        Report report = id == null ? null : reports.findById(id).orElse(null);
        if (report == null || !isVisibleTo(user, report)) throw ApiException.notFound("Report not found.");
        return report;
    }

    private boolean isVisibleTo(AppUser user, Report report) {
        return switch (user.getRole()) {
            case ADMIN -> true;
            case STAFF -> report.getAssignedTo() != null && report.getAssignedTo().getId().equals(user.getId());
            case STUDENT -> report.getOwner().getId().equals(user.getId());
        };
    }

    /** FR-03: the staff member responsible for the building of the item, or null when nobody is. */
    private AppUser routeTo(InventoryItem item) {
        return users.findStaffResponsibleFor(Role.STAFF, item.getBuilding()).stream().findFirst().orElse(null);
    }

    /** FR-11: whatever goes wrong in triage, the report is still accepted with the default priority. */
    private TriageResult runTriage(Valid input) {
        try {
            return triage.triage(input.item(), input.type(), input.note());
        } catch (RuntimeException e) {
            log.warn("Triage unavailable, using the default priority: {}", e.getMessage());
            return TriageRules.fallback();
        }
    }

    private record Valid(InventoryItem item, IssueType type, String note) {}

    private Valid validate(Requests.Report request) {
        List<FieldIssue> issues = new ArrayList<>();
        String itemId = request == null ? null : request.inventoryItemId();
        String typeText = request == null ? null : request.issueType();
        String noteText = request == null || request.comment() == null ? "" : request.comment().trim();

        InventoryItem item = null;
        if (itemId == null || itemId.isBlank()) {
            issues.add(new FieldIssue("inventoryItemId", "Choose the item that has a problem."));
        } else {
            Long number = Ids.parse(itemId);
            if (number != null) item = items.findById(number).orElse(null);
            if (item == null) issues.add(new FieldIssue("inventoryItemId", "This inventory item does not exist."));
        }

        IssueType type = null;
        if (typeText != null) {
            try {
                type = IssueType.valueOf(typeText.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                type = null;
            }
        }
        if (type == null) {
            issues.add(new FieldIssue("issueType", "Choose what is wrong: broken or missing."));
        } else if (item != null && type == IssueType.MISSING && !item.isCanBeMissing()) {
            issues.add(new FieldIssue("issueType", item.getName() + " cannot be reported as missing. Choose broken instead."));
        }

        if (!noteText.isEmpty() && noteText.length() < NOTE_MIN) {
            issues.add(new FieldIssue("comment", "The note must have at least " + NOTE_MIN + " characters, or leave it empty."));
        }
        if (noteText.length() > NOTE_MAX) {
            issues.add(new FieldIssue("comment", "The note can have at most " + NOTE_MAX + " characters."));
        }
        if (!issues.isEmpty()) throw ApiException.validation(issues);
        return new Valid(item, type, noteText.isEmpty() ? null : noteText);
    }
}
