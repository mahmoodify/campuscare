package com.campuscare.web;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Swagger UI and the OpenAPI document inside the real application (H2). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class OpenApiIntegrationTest {

    private static final Set<String> METHODS = Set.of("get", "post", "put", "delete", "patch");

    @Autowired
    MockMvc mvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

    private String document() throws Exception {
        return mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void theDocumentIsPublicAndDescribesTheApiWithTheTokenButton() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi", startsWith("3.")))
                .andExpect(jsonPath("$.info.title").value("CampusCare API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.components.schemas.ErrorResponse").exists());
    }

    @Test
    void swaggerUiIsReachableWithoutAToken() throws Exception {
        int ui = mvc.perform(get("/swagger-ui.html")).andReturn().getResponse().getStatus();
        assertTrue(ui < 400, "swagger-ui.html answered " + ui);   // a redirect to /swagger-ui/index.html
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
    }

    @Test
    void everyEndpointOfTheApplicationIsInTheDocument() throws Exception {
        String json = document();
        Map<String, Object> paths = JsonPath.read(json, "$.paths");
        Set<String> documented = new HashSet<>();
        paths.forEach((path, item) -> ((Map<String, Object>) item).keySet().stream()
                .filter(METHODS::contains)
                .forEach(method -> documented.add(method.toUpperCase() + " " + path)));

        Set<String> missing = new HashSet<>();
        int checked = 0;
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
            if (!entry.getValue().getBeanType().getPackageName().startsWith("com.campuscare.web")) continue;
            for (String pattern : entry.getKey().getPathPatternsCondition().getPatternValues()) {
                for (RequestMethod method : entry.getKey().getMethodsCondition().getMethods()) {
                    checked++;
                    if (!documented.contains(method + " " + pattern)) missing.add(method + " " + pattern);
                }
            }
        }
        assertTrue(checked >= 20, "only " + checked + " endpoints were found");
        assertTrue(missing.isEmpty(), "not in the API document: " + missing);
    }

    @Test
    void everyOperationHasATitleATagAndTheStandardAnswers() throws Exception {
        Map<String, Map<String, Map<String, Object>>> paths = JsonPath.read(document(), "$.paths");
        int operations = 0;
        for (Map.Entry<String, Map<String, Map<String, Object>>> path : paths.entrySet()) {
            for (Map.Entry<String, Map<String, Object>> op : path.getValue().entrySet()) {
                if (!METHODS.contains(op.getKey())) continue;
                operations++;
                String where = op.getKey().toUpperCase() + " " + path.getKey();
                Map<String, Object> operation = op.getValue();
                String summary = (String) operation.get("summary");
                assertTrue(summary != null && !summary.isBlank(), "no summary: " + where);
                String description = (String) operation.get("description");
                assertTrue(description != null && description.length() > 20, "no description: " + where);
                assertFalse(((List<?>) operation.get("tags")).isEmpty(), "no tag: " + where);
                Map<String, Object> responses = (Map<String, Object>) operation.get("responses");
                assertTrue(responses.containsKey("500"), "no 500 answer: " + where);
                boolean publicCall = operation.containsKey("security");
                assertEquals(!publicCall, responses.containsKey("401"), "401 answer: " + where);
            }
        }
        assertTrue(operations >= 20, "only " + operations + " operations");
    }

    @Test
    void onlyLoginIsDocumentedAsNotNeedingAToken() throws Exception {
        Map<String, Map<String, Map<String, Object>>> paths = JsonPath.read(document(), "$.paths");
        Set<String> publicCalls = new HashSet<>();
        paths.forEach((path, item) -> item.forEach((method, operation) -> {
            if (METHODS.contains(method) && operation.containsKey("security")) {
                assertTrue(((List<?>) operation.get("security")).isEmpty(), path);
                publicCalls.add(method.toUpperCase() + " " + path);
            }
        }));
        assertEquals(Set.of("POST /api/v1/auth/login"), publicCalls);
    }

    @Test
    void theRequestBodiesHaveExamples() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.*.properties.email.example", hasItem("student.a@campus.edu")))
                .andExpect(jsonPath("$.components.schemas.*.properties.issueType.example", hasItem("BROKEN")));
    }

    @Test
    void theTagsHaveDescriptions() throws Exception {
        String json = document();
        List<Map<String, Object>> tags = JsonPath.read(json, "$.tags");
        assertNotNull(tags);
        Set<String> names = new HashSet<>();
        tags.forEach(tag -> names.add((String) tag.get("name")));
        assertTrue(names.containsAll(Set.of("Authentication", "Buildings", "Inventory", "Reports", "Notifications", "Administration")), names.toString());
    }
}
