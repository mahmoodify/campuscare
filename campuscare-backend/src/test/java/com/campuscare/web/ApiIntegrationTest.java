package com.campuscare.web;

import com.campuscare.config.CampusCatalog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.campuscare.repository.InventoryItemRepository;
import com.campuscare.service.AiSimulation;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.transaction.annotation.Transactional;

import com.campuscare.config.CampusCatalog;
import com.campuscare.repository.InventoryItemRepository;
import com.campuscare.service.AiSimulation;
import com.jayway.jsonpath.JsonPath;

/**
 * End-to-end tests of the REST API against the demo data (see DemoDataLoader):
 * accounts aysel (student, reports 1, 2, 7), bakhtiyar (student, reports 3, 4, 5, 6),
 * farid (staff, Buildings A and B), leyla (staff, Building C), murad (staff, Buildings D, E and L) and admin.
 * Password: campus123. The campus has 6 buildings, 29 places and 320 inventory items; items are looked up by where they are
 * (itemId), never by number.
 * Every test runs in a transaction that is rolled back, so the tests do not affect each other.
 * This class runs on the in-memory H2 database (no Docker needed); PostgresApiIntegrationTest repeats every test on PostgreSQL.
 */
@SpringBootTest(properties = "campuscare.ai.enabled=false")   // these tests use the built-in rules, whatever AI_ENABLED is set to
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class ApiIntegrationTest {

    private static final String AYSEL = "student.a@campus.edu";
    private static final String BAKHTIYAR = "student.b@campus.edu";
    private static final String FARID = "staff.1@campus.edu";
    private static final String LEYLA = "staff.2@campus.edu";
    private static final String ADMIN = "admin@campus.edu";

    @Autowired
    MockMvc mvc;

    @Autowired
    AiSimulation aiSimulation;

    @Autowired
    InventoryItemRepository inventory;

    @AfterEach
    void resetAiSimulation() {
        aiSimulation.setDown(false);
    }

    // ------------------------------------------------------------------ helpers

    private String token(String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"campus123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.token");
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String email) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token(email)));
    }

    private ResultActions callJson(MockHttpServletRequestBuilder request, String email, String json) throws Exception {
        return call(request.contentType(MediaType.APPLICATION_JSON).content(json), email);
    }

    /** The id of an inventory item, found by building, place ("Floor 2") and item name. */
    private String itemId(String building, String space, String name) {
        return String.valueOf(inventory.findByBuilding_NameAndSpace_NameAndName(building, space, name)
                .orElseThrow(() -> new AssertionError("No item " + name + " in " + building + ", " + space)).getId());
    }

    private static String report(String itemId, String issueType, String comment) {
        return "{\"inventoryItemId\":\"" + itemId + "\",\"issueType\":\"" + issueType + "\""
                + (comment == null ? "" : ",\"comment\":\"" + comment + "\"") + "}";
    }

    // ------------------------------------------------------------------ authentication (FR-02)

    @Test
    void loginReturnsTokenAndProfile() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + FARID + "\",\"password\":\"campus123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.role").value("STAFF"))
                .andExpect(jsonPath("$.data.user.buildings[0]").value("Building A"))
                .andExpect(jsonPath("$.data.user.buildings[1]").value("Building B"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + AYSEL + "\",\"password\":\"campus123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.user.buildings").doesNotExist());
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameError() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + AYSEL + "\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@campus.edu\",\"password\":\"campus123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void loginValidatesInput() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details.length()").value(2));
    }

    @Test
    void protectedEndpointsNeedAValidToken() throws Exception {
        mvc.perform(get("/api/v1/reports"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));

        mvc.perform(get("/api/v1/reports").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void meReturnsTheSignedInUser() throws Exception {
        call(get("/api/v1/me"), LEYLA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Leyla Maintenance"))
                .andExpect(jsonPath("$.data.buildings[0]").value("Building C"));
    }

    // ------------------------------------------------------------------ visibility and ownership

    @Test
    void studentsOnlySeeTheirOwnReports() throws Exception {
        call(get("/api/v1/reports"), AYSEL)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(3))
                .andExpect(jsonPath("$.data.length()").value(3));
        call(get("/api/v1/reports"), BAKHTIYAR)
                .andExpect(jsonPath("$.meta.total").value(4));
    }

    @Test
    void someoneElsesReportLooksLikeItDoesNotExist() throws Exception {
        call(get("/api/v1/reports/3"), AYSEL)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        call(get("/api/v1/reports/9999"), AYSEL)
                .andExpect(status().isNotFound());
        call(get("/api/v1/reports/abc"), AYSEL)
                .andExpect(status().isNotFound());
    }

    @Test
    void staffOnlySeeReportsAssignedToThem() throws Exception {
        call(get("/api/v1/reports"), LEYLA)
                .andExpect(jsonPath("$.meta.total").value(0));
        call(get("/api/v1/reports"), FARID)
                .andExpect(jsonPath("$.meta.total").value(7));
        call(get("/api/v1/reports/1"), LEYLA)
                .andExpect(status().isNotFound());
    }

    @Test
    void adminSeesEverythingAndCanSortAndFilter() throws Exception {
        call(get("/api/v1/reports"), ADMIN)
                .andExpect(jsonPath("$.meta.total").value(7));
        call(get("/api/v1/reports?sort=-priority&perPage=3"), ADMIN)
                .andExpect(jsonPath("$.data[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.meta.perPage").value(3));
        call(get("/api/v1/reports?status=RESOLVED"), ADMIN)
                .andExpect(jsonPath("$.meta.total").value(2));
        call(get("/api/v1/reports?status=BOGUS"), ADMIN)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        call(get("/api/v1/reports?sort=status"), ADMIN)
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsInventoryItemsAndFiltersByBuilding() throws Exception {
        call(get("/api/v1/inventory-items?perPage=100"), AYSEL)
                .andExpect(jsonPath("$.meta.total").value(CampusCatalog.itemCount()))
                .andExpect(jsonPath("$.data.length()").value(100))
                .andExpect(jsonPath("$.data[0].name").value("Sofa"))
                .andExpect(jsonPath("$.data[0].canBeMissing").value(true))
                .andExpect(jsonPath("$.data[4].name").value("Window/Glass"))
                .andExpect(jsonPath("$.data[4].canBeMissing").value(false))
                .andExpect(jsonPath("$.data[7].name").value("CCTV"))
                .andExpect(jsonPath("$.data[7].safetyCritical").value(true))
                .andExpect(jsonPath("$.data[0].safetyCritical").value(false));
        call(get("/api/v1/inventory-items?building=Building A"), AYSEL).andExpect(jsonPath("$.meta.total").isNumber());
        call(get("/api/v1/inventory-items?building=building d"), AYSEL).andExpect(jsonPath("$.meta.total").isNumber());
        call(get("/api/v1/inventory-items?building=Building Z"), AYSEL).andExpect(jsonPath("$.meta.total").value(0));
    }

    @Test
    void listsBuildingsWithTheirFloorsAndPlaces() throws Exception {
        call(get("/api/v1/buildings"), AYSEL)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(6))
                .andExpect(jsonPath("$.data[0].name").value("Building A"))
                .andExpect(jsonPath("$.data[0].description").doesNotExist())
                .andExpect(jsonPath("$.data[0].floors.length()").value(4))
                .andExpect(jsonPath("$.data[0].floors[0]").value(1))
                .andExpect(jsonPath("$.data[0].floors[3]").value(4))
                .andExpect(jsonPath("$.data[0].spaces[0].name").value("Level 1"))
                .andExpect(jsonPath("$.data[0].spaces[0].type").value("AREA"))
                // Building B starts at Level 0
                .andExpect(jsonPath("$.data[1].floors[0]").value(0))
                .andExpect(jsonPath("$.data[1].spaces[0].name").value("Level 0"))
                // Building C (Canteen): levels 1 and 2 with C101 Auditorium on Level 1
                .andExpect(jsonPath("$.data[2].name").value("Building C"))
                .andExpect(jsonPath("$.data[2].description").value("Canteen"))
                .andExpect(jsonPath("$.data[2].floors.length()").value(2))
                .andExpect(jsonPath("$.data[2].spaces[1].name").value("C101 - Auditorium"))
                .andExpect(jsonPath("$.data[2].spaces[1].type").value("AUDITORIUM"))
                .andExpect(jsonPath("$.data[2].spaces[1].label").value("C101 - Auditorium (Level 1)"))
                .andExpect(jsonPath("$.data[5].name").value("Building L"))
                .andExpect(jsonPath("$.data[5].description").value("Library"));
    }

    @Test
    void buildingsNeedASignedInUser() throws Exception {
        mvc.perform(get("/api/v1/buildings"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void inventoryCanBeFilteredByPlace() throws Exception {
        String buildings = call(get("/api/v1/buildings"), AYSEL).andReturn().getResponse().getContentAsString();
        String auditoriumOfC = JsonPath.read(buildings, "$.data[2].spaces[1].id");
        String levelOneOfA = JsonPath.read(buildings, "$.data[0].spaces[0].id");

        call(get("/api/v1/inventory-items?space=" + auditoriumOfC), AYSEL)
                .andExpect(jsonPath("$.meta.total").value(8))
                .andExpect(jsonPath("$.data[0].name").value("Chair"))
                .andExpect(jsonPath("$.data[0].building").value("Building C"))
                .andExpect(jsonPath("$.data[0].space").value("C101 - Auditorium"))
                .andExpect(jsonPath("$.data[0].spaceType").value("AUDITORIUM"))
                .andExpect(jsonPath("$.data[0].floor").value(1))
                .andExpect(jsonPath("$.data[0].location").value("C101 - Auditorium (Level 1)"))
                .andExpect(jsonPath("$.data[0].spaceId").value(auditoriumOfC));
        call(get("/api/v1/inventory-items?space=" + levelOneOfA), AYSEL)
                .andExpect(jsonPath("$.meta.total").value(9))
                .andExpect(jsonPath("$.data[0].location").value("Level 1"))
                .andExpect(jsonPath("$.data[0].spaceType").value("AREA"));
        // a place and a building that do not belong together give an empty list
        call(get("/api/v1/inventory-items?space=" + auditoriumOfC + "&building=Building A"), AYSEL)
                .andExpect(jsonPath("$.meta.total").value(0));
        call(get("/api/v1/inventory-items?space=" + auditoriumOfC + "&building=building c"), AYSEL)
                .andExpect(jsonPath("$.meta.total").value(8));
        call(get("/api/v1/inventory-items?space=999999"), AYSEL)
                .andExpect(jsonPath("$.meta.total").value(0));
        call(get("/api/v1/inventory-items?space=abc"), AYSEL)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void fixedItemCannotBeReportedAsMissing() throws Exception {
        callJson(post("/api/v1/reports"), AYSEL, report(itemId("Building A", "Level 1", "Air conditioner"), "MISSING", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        callJson(post("/api/v1/reports"), AYSEL, report(itemId("Building A", "Level 1", "Chair"), "MISSING", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.issueType").value("MISSING"));
    }

    // ------------------------------------------------------------------ creating reports (FR-01, FR-03, FR-07, FR-09)

    @Test
    void safetyReportIsHighPriorityRoutedToStaffAndNotified() throws Exception {
        callJson(post("/api/v1/reports"), AYSEL, report(itemId("Building B", "Level 1", "CCTV"), "BROKEN", null))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.priority").value("HIGH"))
                .andExpect(jsonPath("$.data.aiTriaged").value(true))
                .andExpect(jsonPath("$.data.assignedToName").value("Farid Maintenance"))
                .andExpect(jsonPath("$.data.ownerName").value("Aysel Student"))
                .andExpect(jsonPath("$.data.comment").doesNotExist());

        call(get("/api/v1/notifications"), FARID)
                .andExpect(jsonPath("$.data[0].type").value("NEW_REPORT"))
                .andExpect(jsonPath("$.data[0].title").value("New report: CCTV"))
                .andExpect(jsonPath("$.data[0].read").value(false));
    }

    @Test
    void reportByBakhtiyarInAnyBuildingGoesToFaridAndNotifiesAdmin() throws Exception {
        callJson(post("/api/v1/reports"), BAKHTIYAR, report(itemId("Building C", "C202 - ADA Innovation Center", "Printer"), "BROKEN", "Paper tray is jammed"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.data.assignedToName").value("Farid Maintenance"))
                .andExpect(jsonPath("$.data.comment").value("Paper tray is jammed"));

        call(get("/api/v1/notifications"), FARID)
                .andExpect(jsonPath("$.data[0].title").value("New report: Printer"));
        call(get("/api/v1/notifications"), ADMIN)
                .andExpect(jsonPath("$.data[0].title").value("New report: Printer"));
    }

    @Test
    void duplicateOpenReportIsRejected() throws Exception {
        callJson(post("/api/v1/reports"), BAKHTIYAR, report(itemId("Building A", "Level 1", "CCTV"), "BROKEN", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));
    }

    @Test
    void invalidReportListsEveryProblem() throws Exception {
        callJson(post("/api/v1/reports"), AYSEL, report("999999", "WRONG", "ab"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details.length()").value(3));
    }

    @Test
    void fieldsTheClientMayNotSetAreRejected() throws Exception {
        callJson(post("/api/v1/reports"), AYSEL,
                "{\"inventoryItemId\":\"1\",\"issueType\":\"BROKEN\",\"priority\":\"HIGH\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
        callJson(post("/api/v1/reports"), AYSEL, "not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
    }

    @Test
    void staffCannotCreateReports() throws Exception {
        callJson(post("/api/v1/reports"), FARID, report("1", "BROKEN", null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    // ------------------------------------------------------------------ edit and withdraw

    @Test
    void studentCanEditAPendingReport() throws Exception {
        callJson(put("/api/v1/reports/1"), AYSEL, report(itemId("Building A", "Level 2", "Light"), "BROKEN", "Now it buzzes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comment").value("Now it buzzes"));
    }

    @Test
    void changingTheItemTriagesAndRoutesAgain() throws Exception {
        callJson(put("/api/v1/reports/1"), AYSEL, report(itemId("Building C", "Level 1", "CCTV"), "BROKEN", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.priority").value("HIGH"))
                .andExpect(jsonPath("$.data.assignedToName").value("Farid Maintenance"));
    }

    @Test
    void studentCannotEditOrWithdrawAReportThatIsInProgress() throws Exception {
        callJson(put("/api/v1/reports/2"), AYSEL, report("4", "MISSING", "Still missing"))
                .andExpect(status().isConflict());
        call(delete("/api/v1/reports/2"), AYSEL)
                .andExpect(status().isConflict());
    }

    @Test
    void studentCanWithdrawAPendingReport() throws Exception {
        call(delete("/api/v1/reports/1"), AYSEL)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        call(get("/api/v1/reports/1"), AYSEL)
                .andExpect(status().isNotFound());
    }

    @Test
    void studentCannotTouchSomeoneElsesReport() throws Exception {
        callJson(put("/api/v1/reports/3"), AYSEL, report("3", "BROKEN", null)).andExpect(status().isNotFound());
        call(delete("/api/v1/reports/3"), AYSEL).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ status workflow (FR-04, FR-05, FR-06)

    @Test
    void staffMoveAReportThroughTheWorkflowAndTheStudentIsNotified() throws Exception {
        callJson(put("/api/v1/reports/1/status"), FARID, "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.inspectedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.minutesToInspect").isNumber())
                .andExpect(jsonPath("$.data.resolvedAt").doesNotExist());

        callJson(put("/api/v1/reports/1/status"), FARID, "{\"status\":\"RESOLVED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolvedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.minutesToResolve").isNumber());

        callJson(put("/api/v1/reports/1/status"), FARID, "{\"status\":\"RESOLVED\"}")
                .andExpect(status().isConflict());

        call(get("/api/v1/notifications"), AYSEL)
                .andExpect(jsonPath("$.data[0].type").value("STATUS_CHANGED"))
                .andExpect(jsonPath("$.data[0].title").value("Report update: Light"));
    }

    @Test
    void aStepCannotBeSkipped() throws Exception {
        callJson(put("/api/v1/reports/3/status"), FARID, "{\"status\":\"RESOLVED\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("A pending report cannot move to resolved."));
        callJson(put("/api/v1/reports/3/status"), FARID, "{\"status\":\"FINISHED\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyStaffAndAdminsChangeStatus() throws Exception {
        callJson(put("/api/v1/reports/1/status"), AYSEL, "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isForbidden());
        callJson(put("/api/v1/reports/1/status"), LEYLA, "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ dashboard and summaries (FR-08, FR-10)

    @Test
    void adminDashboardNumbers() throws Exception {
        call(get("/api/v1/metrics/maintenance"), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalReports").value(7))
                .andExpect(jsonPath("$.data.byStatus.PENDING").value(3))
                .andExpect(jsonPath("$.data.byStatus.IN_PROGRESS").value(2))
                .andExpect(jsonPath("$.data.byStatus.RESOLVED").value(2))
                .andExpect(jsonPath("$.data.averageMinutesToInspect").isNumber())
                .andExpect(jsonPath("$.data.averageMinutesToResolve").isNumber())
                .andExpect(jsonPath("$.data.openReportsByBuilding.length()").value(6))
                .andExpect(jsonPath("$.data.openReportsByBuilding[0].building").value("Building A"))
                .andExpect(jsonPath("$.data.openReportsByBuilding[0].open").value(2))
                .andExpect(jsonPath("$.data.openReportsByBuilding[3].building").value("Building D"))
                .andExpect(jsonPath("$.data.openReportsByBuilding[3].open").value(0));
    }

    @Test
    void adminOnlyEndpointsRejectOtherRoles() throws Exception {
        call(get("/api/v1/metrics/maintenance"), AYSEL)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        call(get("/api/v1/summaries"), FARID).andExpect(status().isForbidden());
        call(get("/api/v1/system/status"), AYSEL).andExpect(status().isForbidden());
    }

    @Test
    void adminCanGenerateAndListWeeklySummaries() throws Exception {
        call(post("/api/v1/summaries/generate"), ADMIN)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.source").value("FALLBACK"))
                .andExpect(jsonPath("$.data.totals.reports").value(7))
                .andExpect(jsonPath("$.data.totals.open").value(5))
                .andExpect(jsonPath("$.data.highlights").isNotEmpty());

        call(get("/api/v1/summaries"), ADMIN)
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    // ------------------------------------------------------------------ AI outage (FR-11) and system status

    @Test
    void reportsAreStillAcceptedWhenAiTriageIsDown() throws Exception {
        callJson(put("/api/v1/system/ai-simulation"), ADMIN, "{\"down\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiTriage").value("DOWN"));

        callJson(post("/api/v1/reports"), AYSEL, report(itemId("Building B", "Level 1", "CCTV"), "BROKEN", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.data.aiTriaged").value(false));

        call(get("/api/v1/system/status"), ADMIN)
                .andExpect(jsonPath("$.data.api").value("UP"))
                .andExpect(jsonPath("$.data.aiTriage").value("DOWN"));

        callJson(put("/api/v1/system/ai-simulation"), ADMIN, "{\"down\":false}")
                .andExpect(jsonPath("$.data.aiTriage").value("UP"));
    }

    // ------------------------------------------------------------------ notifications and push token (FR-07)

    @Test
    void notificationsCanBeMarkedAsRead() throws Exception {
        call(get("/api/v1/notifications"), FARID)
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].read").value(false));

        call(put("/api/v1/notifications/read-all"), FARID).andExpect(status().isOk());

        call(get("/api/v1/notifications"), FARID)
                .andExpect(jsonPath("$.data[0].read").value(true))
                .andExpect(jsonPath("$.data[1].read").value(true));
    }

    @Test
    void aNotificationOfSomeoneElseIsNotFound() throws Exception {
        String body = call(get("/api/v1/notifications"), FARID).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.data[0].id");
        call(put("/api/v1/notifications/" + id + "/read"), AYSEL).andExpect(status().isNotFound());
        call(put("/api/v1/notifications/" + id + "/read"), FARID).andExpect(status().isOk());
    }

    @Test
    void pushTokenMustLookLikeAnExpoToken() throws Exception {
        callJson(put("/api/v1/me/push-token"), FARID, "{\"token\":\"ExponentPushToken[abc123]\"}")
                .andExpect(status().isOk());
        callJson(put("/api/v1/me/push-token"), FARID, "{\"token\":\"abc\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    // ------------------------------------------------------------------ errors

    @Test
    void unknownPathsAndMethodsUseTheErrorEnvelope() throws Exception {
        call(get("/api/v1/nothing-here"), AYSEL)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        call(delete("/api/v1/inventory-items"), AYSEL)
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }
}
