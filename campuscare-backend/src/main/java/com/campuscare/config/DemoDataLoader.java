package com.campuscare.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.campuscare.domain.AppUser;
import com.campuscare.domain.Building;
import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.IssueType;
import com.campuscare.domain.Notification;
import com.campuscare.domain.NotificationType;
import com.campuscare.domain.Priority;
import com.campuscare.domain.Report;
import com.campuscare.domain.ReportStatus;
import com.campuscare.domain.Role;
import com.campuscare.domain.Space;
import com.campuscare.domain.SummarySource;
import com.campuscare.domain.WeeklySummary;
import com.campuscare.repository.BuildingRepository;
import com.campuscare.repository.InventoryItemRepository;
import com.campuscare.repository.NotificationRepository;
import com.campuscare.repository.ReportRepository;
import com.campuscare.repository.SpaceRepository;
import com.campuscare.repository.UserRepository;
import com.campuscare.repository.WeeklySummaryRepository;
import com.campuscare.rules.ReportFact;
import com.campuscare.rules.SummaryComposer;
import com.campuscare.rules.SummaryDraft;

/**
 * Fills an empty database with the same demo data the frontend uses in mock mode: six accounts and seven reports in
 * different states (times are relative to "now"), on top of the campus structure (six buildings, their places and the
 * inventory, see {@link CampusCatalog}).
 * Runs only when campuscare.demo.seed=true and the users table is empty. Password of every account: campus123.
 */
@Component
@ConditionalOnProperty(prefix = "campuscare.demo", name = "seed", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    public static final String DEMO_PASSWORD = "campus123";

    private final BuildingRepository buildings;
    private final UserRepository users;
    private final SpaceRepository spaces;
    private final InventoryItemRepository items;
    private final ReportRepository reports;
    private final NotificationRepository notifications;
    private final WeeklySummaryRepository summaries;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public DemoDataLoader(BuildingRepository buildings, UserRepository users, SpaceRepository spaces,
                          InventoryItemRepository items, ReportRepository reports, NotificationRepository notifications,
                          WeeklySummaryRepository summaries, PasswordEncoder encoder, Clock clock) {
        this.buildings = buildings;
        this.users = users;
        this.spaces = spaces;
        this.items = items;
        this.reports = reports;
        this.notifications = notifications;
        this.summaries = summaries;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) return;
        Instant now = clock.instant();

        // Buildings, places and items come from the Flyway migrations on PostgreSQL. On H2 nothing creates them, so do it here.
        if (buildings.count() == 0) createInventory();
        Building a = building("Building A");
        Building c = building("Building C");

        String hash = encoder.encode(DEMO_PASSWORD);
        AppUser aysel = users.save(new AppUser("Aysel Student", "student.a@campus.edu", hash, Role.STUDENT));
        AppUser bakhtiyar = users.save(new AppUser("Bakhtiyar Student", "student.b@campus.edu", hash, Role.STUDENT));
        AppUser farid = new AppUser("Farid Maintenance", "staff.1@campus.edu", hash, Role.STAFF);
        farid.getBuildings().add(a);
        farid.getBuildings().add(building("Building B"));
        farid.getBuildings().add(c);
        farid.getBuildings().add(building("Building D"));
        farid.getBuildings().add(building("Building E"));
        farid.getBuildings().add(building("Building L"));
        users.save(farid);
        AppUser leyla = new AppUser("Leyla Maintenance", "staff.2@campus.edu", hash, Role.STAFF);
        leyla.getBuildings().add(c);
        users.save(leyla);
        AppUser murad = new AppUser("Murad Maintenance", "staff.3@campus.edu", hash, Role.STAFF);
        murad.getBuildings().add(building("Building D"));
        murad.getBuildings().add(building("Building E"));
        murad.getBuildings().add(building("Building L"));
        users.save(murad);
        AppUser admin = users.save(new AppUser("Admin Office", "admin@campus.edu", hash, Role.ADMIN));

        InventoryItem light = item("Building A", "Level 2", "Light");
        InventoryItem smartboard = item("Building B", "B101 - Classroom", "Smartboard");
        InventoryItem cctvA = item("Building A", "Level 1", "CCTV");
        InventoryItem whiteboard = item("Building C", "C205 - Group Study Room", "Whiteboard");
        InventoryItem chair = item("Building B", "Level 2", "Chair");
        InventoryItem cctvC = item("Building C", "Level 2", "CCTV");
        InventoryItem airConditioner = item("Building B", "Level 3", "Air conditioner");

        Report r1 = report(now, light, IssueType.BROKEN, "Flickers all the time", ReportStatus.PENDING, Priority.MEDIUM, true, aysel, farid, mins(300), null, null);
        Report r2 = report(now, smartboard, IssueType.BROKEN, "The screen stays black", ReportStatus.IN_PROGRESS, Priority.MEDIUM, true, aysel, farid, mins(26 * 60), mins(25 * 60 + 30), null);
        Report r3 = report(now, cctvA, IssueType.BROKEN, "Camera feed is offline", ReportStatus.PENDING, Priority.HIGH, true, bakhtiyar, farid, mins(120), null, null);
        Report r4 = report(now, whiteboard, IssueType.BROKEN, "Marker tray is cracked", ReportStatus.RESOLVED, Priority.MEDIUM, true, bakhtiyar, farid, mins(52 * 60), mins(51 * 60 + 15), mins(48 * 60 + 30));
        Report r5 = report(now, chair, IssueType.BROKEN, null, ReportStatus.PENDING, Priority.LOW, true, bakhtiyar, farid, mins(60), null, null);
        Report r6 = report(now, cctvC, IssueType.BROKEN, "Lens cover is damaged", ReportStatus.IN_PROGRESS, Priority.HIGH, true, bakhtiyar, farid, mins(8 * 60), mins(7 * 60), null);
        Report r7 = report(now, airConditioner, IssueType.BROKEN, "It only blows warm air", ReportStatus.RESOLVED, Priority.MEDIUM, false, aysel, farid, mins(74 * 60), mins(72 * 60), mins(70 * 60));
        List<Report> all = List.of(r1, r2, r3, r4, r5, r6, r7);

        note(farid, NotificationType.NEW_REPORT, "New report: CCTV",
                "CCTV is broken in Building A, Level 1. Priority HIGH.", r3, now.minus(mins(120)));
        note(admin, NotificationType.NEW_REPORT, "New report: CCTV",
                "CCTV is broken in Building A, Level 1. Priority HIGH.", r3, now.minus(mins(120)));
        note(farid, NotificationType.NEW_REPORT, "New report: Chair",
                "Chair is broken in Building B, Level 2. Priority LOW.", r5, now.minus(mins(60)));
        note(admin, NotificationType.NEW_REPORT, "New report: Chair",
                "Chair is broken in Building B, Level 2. Priority LOW.", r5, now.minus(mins(60)));
        note(aysel, NotificationType.STATUS_CHANGED, "Report update: Smartboard",
                "Maintenance has started inspecting this issue.", r2, now.minus(mins(25 * 60)));
        note(aysel, NotificationType.STATUS_CHANGED, "Report update: Air conditioner",
                "Your report was resolved.", r7, now.minus(mins(70 * 60)));

        // One earlier weekly summary, so the administrator screen is not empty.
        Instant end = now.minus(Duration.ofDays(1));
        Instant start = end.minus(Duration.ofDays(7));
        List<ReportFact> week = all.stream().filter(r -> !r.getCreatedAt().isBefore(start) && !r.getCreatedAt().isAfter(end))
                .map(DemoDataLoader::fact).toList();
        SummaryDraft draft = SummaryComposer.compose(week);
        summaries.save(new WeeklySummary(start, end, end, SummarySource.FALLBACK, draft.headline(), draft.highlights(),
                draft.reports(), draft.resolved(), draft.open()));

        log.info("Demo data loaded: 6 accounts (password '{}'), 7 reports.", DEMO_PASSWORD);
    }

    private Building building(String name) {
        return buildings.findAll().stream().filter(b -> b.getName().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Demo data needs the building '" + name + "'. Check the migrations."));
    }

    private InventoryItem item(String building, String space, String name) {
        return items.findByBuilding_NameAndSpace_NameAndName(building, space, name)
                .orElseThrow(() -> new IllegalStateException(
                        "Demo data needs the item '" + name + "' in " + building + ", " + space + ". Check the migrations."));
    }

    /** The campus structure of CampusCatalog (the same data as migration V4 creates on PostgreSQL). Only used without Flyway (H2). */
    private void createInventory() {
        Map<String, Building> byName = new HashMap<>();
        for (CampusCatalog.BuildingSpec b : CampusCatalog.buildings()) {
            byName.put(b.name(), buildings.save(new Building(b.name(), b.description())));
        }
        for (CampusCatalog.SpaceSpec s : CampusCatalog.spaces()) {
            Space space = spaces.save(new Space(byName.get(s.building()), s.floor(), s.name(), s.kind()));
            for (CampusCatalog.ItemType t : CampusCatalog.itemTypes()) {
                if (t.standsIn(s.profile())) items.save(new InventoryItem(t.name(), t.category(), space, t.safetyCritical(), t.canBeMissing()));
            }
        }
    }

    private static Duration mins(long minutes) {
        return Duration.ofMinutes(minutes);
    }

    private Report report(Instant now, InventoryItem item, IssueType type, String note, ReportStatus status, Priority priority,
                          boolean aiTriaged, AppUser owner, AppUser staff, Duration created, Duration inspected, Duration resolved) {
        Report r = new Report(item, type, note, priority, aiTriaged, owner, staff, now.minus(created));
        r.restoreProgress(status, inspected == null ? null : now.minus(inspected), resolved == null ? null : now.minus(resolved));
        return reports.save(r);
    }

    private void note(AppUser user, NotificationType type, String title, String body, Report report, Instant at) {
        notifications.save(new Notification(user, type, title, body, report, at));
    }

    private static ReportFact fact(Report r) {
        InventoryItem i = r.getInventoryItem();
        return new ReportFact(r.getStatus(), i.getBuilding().getName(), i.getCategory(), i.isSafetyCritical(),
                r.getCreatedAt(), r.getInspectedAt(), r.getResolvedAt());
    }
}
