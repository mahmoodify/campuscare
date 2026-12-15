package com.campuscare.web;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The monitoring layer inside the real application (H2, Telegram off, so alerts only go to the log):
 * who may see which actuator endpoint, the request id, and the test-alert endpoint.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class MonitoringApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    private String token(String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"campus123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.token");
    }

    private ResultActions as(MockHttpServletRequestBuilder request, String email) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token(email)));
    }

    @Test
    void healthIsPublicButShowsOnlyTheStatusToAnonymousCallers() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void administratorsSeeTheHealthComponents() throws Exception {
        as(get("/actuator/health"), "admin@campus.edu")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.db.status").value("UP"));
    }

    @Test
    void studentsDoNotSeeTheHealthComponents() throws Exception {
        as(get("/actuator/health"), "student.a@campus.edu")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void theLivenessAndReadinessProbesArePublic() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void metricsAndInfoAreForAdministratorsOnly() throws Exception {
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        as(get("/actuator/metrics"), "student.a@campus.edu").andExpect(status().isForbidden());
        as(get("/actuator/metrics"), "staff.1@campus.edu").andExpect(status().isForbidden());
        as(get("/actuator/metrics"), "admin@campus.edu").andExpect(status().isOk());

        mvc.perform(get("/actuator/info")).andExpect(status().isUnauthorized());
        as(get("/actuator/info"), "admin@campus.edu")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("CampusCare Backend"));
    }

    @Test
    void endpointsThatAreNotExposedAreNotFoundEvenForAdministrators() throws Exception {
        as(get("/actuator/env"), "admin@campus.edu").andExpect(status().isNotFound());
        as(get("/actuator/heapdump"), "admin@campus.edu").andExpect(status().isNotFound());
    }

    @Test
    void everyResponseCarriesARequestId() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(result -> assertEquals(8, result.getResponse().getHeader("X-Request-Id").length()));
    }

    @Test
    void aSafeRequestIdFromTheClientIsKeptAnUnsafeOneIsReplaced() throws Exception {
        mvc.perform(get("/actuator/health").header("X-Request-Id", "demo-request-42"))
                .andExpect(header().string("X-Request-Id", "demo-request-42"));
        mvc.perform(get("/actuator/health").header("X-Request-Id", "bad id with spaces\tand tabs"))
                .andExpect(header().string("X-Request-Id", not(is("bad id with spaces\tand tabs"))));
    }

    @Test
    void theRequestIdIsAlsoOnErrorResponses() throws Exception {
        mvc.perform(get("/api/v1/reports"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void administratorsCanSendATestAlert() throws Exception {
        as(post("/api/v1/system/test-alert"), "admin@campus.edu")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.channel").value("log"))
                .andExpect(jsonPath("$.data.delivered").value(true))
                .andExpect(jsonPath("$.message").value("Telegram is not enabled. The test alert was only written to the log."));
    }

    @Test
    void othersCannotSendATestAlert() throws Exception {
        mvc.perform(post("/api/v1/system/test-alert")).andExpect(status().isUnauthorized());
        as(post("/api/v1/system/test-alert"), "student.a@campus.edu").andExpect(status().isForbidden());
        as(post("/api/v1/system/test-alert"), "staff.1@campus.edu").andExpect(status().isForbidden());
    }
}
