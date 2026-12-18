package com.campuscare.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.campuscare.ai.FakeOpenAi;
import com.campuscare.repository.InventoryItemRepository;
import com.campuscare.service.AiSimulation;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * The AI layer inside the real application: AI is switched on and pointed at a local fake OpenAI server,
 * so no key, network or money is needed. Runs on the in-memory H2 database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class AiApiIntegrationTest {

    private static final FakeOpenAi FAKE = new FakeOpenAi();

    @DynamicPropertySource
    static void ai(DynamicPropertyRegistry registry) {
        registry.add("campuscare.ai.enabled", () -> "true");
        registry.add("campuscare.ai.api-key", () -> "sk-test-not-a-real-key");
        registry.add("campuscare.ai.base-url", FAKE::baseUrl);
        registry.add("campuscare.ai.model", () -> "gpt-4o-mini");
    }

    @AfterAll
    static void stopFake() {
        FAKE.close();
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    AiSimulation aiSimulation;

    @Autowired
    InventoryItemRepository inventory;

    @BeforeEach
    void clearFake() {
        FAKE.reset();
    }

    @AfterEach
    void resetSimulation() {
        aiSimulation.setDown(false);
    }

    private String token(String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"campus123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.token");
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String email) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token(email)));
    }

    private String itemId(String building, String space, String name) {
        return String.valueOf(inventory.findByBuilding_NameAndSpace_NameAndName(building, space, name).orElseThrow().getId());
    }

    private ResultActions createReport(String itemId, String comment) throws Exception {
        String json = "{\"inventoryItemId\":\"" + itemId + "\",\"issueType\":\"BROKEN\",\"comment\":\"" + comment + "\"}";
        return call(post("/api/v1/reports").contentType(MediaType.APPLICATION_JSON).content(json), "student.a@campus.edu");
    }

    @Test
    void thePriorityComesFromTheModel() throws Exception {
        FAKE.replyContent("{\"reason\":\"A cracked tray is cosmetic.\",\"priority\":\"LOW\"}");
        createReport(itemId("Building C", "C205 - Group Study Room", "Whiteboard"), "Marker tray is cracked")   // a whiteboard is not safety-critical
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.priority").value("LOW"))
                .andExpect(jsonPath("$.data.aiTriaged").value(true));
        org.junit.jupiter.api.Assertions.assertEquals(1, FAKE.calls());
    }

    @Test
    void aSafetyCriticalItemStaysHighWhateverTheModelSays() throws Exception {
        FAKE.replyContent("{\"reason\":\"Looks minor.\",\"priority\":\"LOW\"}");
        createReport(itemId("Building B", "Level 1", "CCTV"), "Camera feed is offline")   // CCTV is safety-critical
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.priority").value("HIGH"))
                .andExpect(jsonPath("$.data.aiTriaged").value(true));
    }

    @Test
    void whenTheModelFailsTheReportIsStillAcceptedWithMedium() throws Exception {
        FAKE.reply(500, "{\"error\":{\"message\":\"boom\"}}");
        createReport(itemId("Building C", "C205 - Group Study Room", "Whiteboard"), "Marker tray is cracked")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.data.aiTriaged").value(false));
    }

    @Test
    void theDemoOutageSwitchStopsTheCallAndStatusSaysDown() throws Exception {
        aiSimulation.setDown(true);
        createReport(itemId("Building C", "C205 - Group Study Room", "Whiteboard"), "Marker tray is cracked")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.aiTriaged").value(false));
        call(get("/api/v1/system/status"), "admin@campus.edu").andExpect(jsonPath("$.data.aiTriage").value("DOWN"));
        org.junit.jupiter.api.Assertions.assertEquals(0, FAKE.calls());
    }

    @Test
    void theWeeklySummaryIsWrittenByTheModelWhenItsNumbersAreInTheData() throws Exception {
        FAKE.replyContent("{\"headline\":\"A busy week with several open reports.\","
                + "\"highlights\":[\"Safety-critical reports need attention first.\"]}");
        call(post("/api/v1/summaries/generate"), "admin@campus.edu")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.source").value("AI"))
                .andExpect(jsonPath("$.data.headline").value("A busy week with several open reports."))
                .andExpect(jsonPath("$.data.totals.reports").value(7));
    }

    @Test
    void theWeeklySummaryFallsBackToTheTemplateWhenTheModelFails() throws Exception {
        FAKE.reply(500, "{}").reply(500, "{}");   // the first call and its one retry
        call(post("/api/v1/summaries/generate"), "admin@campus.edu")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.source").value("FALLBACK"))
                .andExpect(jsonPath("$.data.totals.reports").value(7));
    }
}
