package com.campuscare.config;

import com.campuscare.dto.ErrorResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Describes the API for Swagger UI (/swagger-ui.html) and the OpenAPI document (/v3/api-docs):
 * title, the JWT "Authorize" button, and the error answers that every endpoint can give.
 * The endpoint texts are on the controllers (@Tag, @Operation). See docs/API_DOCS.md.
 */
@Configuration
public class OpenApiConfig {

    static final String BEARER = "bearerAuth";

    @Bean
    OpenAPI campusCareOpenApi(ObjectProvider<BuildProperties> build) {
        BuildProperties properties = build.getIfAvailable();
        String version = properties == null ? "0.1.0" : properties.getVersion();
        return new OpenAPI()
                .info(new Info()
                        .title("CampusCare API")
                        .version(version)
                        .description("""
                                REST API of **CampusCare: University Inventory & Maintenance Reporting System** (CSCI 3509, Team 13).

                                **How to try it here:** call `POST /api/v1/auth/login`, copy the `token` from the answer, click **Authorize** \
                                (top right) and paste it. With the demo data (`DEMO_SEED=true`) you can sign in as `student.a@campus.edu`, \
                                `staff.1@campus.edu` or `admin@campus.edu`, password `campus123`.

                                **Answers:** success is `{ success: true, message, data, meta }` (`meta` only on lists), errors are \
                                `{ success: false, error: { code, message, details } }`. Ids are strings of digits. \
                                The full contract is in `docs/API_CONTRACT.md`.""")
                        .contact(new Contact().name("Team 13, CSCI 3509 Intro to Software Engineering")))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("The token from POST /api/v1/auth/login. Paste only the token, without the word Bearer.")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /**
     * Adds what every endpoint shares, so it is not repeated on 19 methods: the ErrorResponse schema, and the answers
     * 400 (when the call has input), 401 and 403 (when it needs a token) and 500. Specific answers (404, 409 ...)
     * are written in the description of the endpoint.
     */
    @Bean
    OpenApiCustomizer standardErrorAnswers() {
        return openApi -> {
            Components components = openApi.getComponents() == null ? new Components() : openApi.getComponents();
            openApi.setComponents(components);
            ModelConverters.getInstance().read(ErrorResponse.class).forEach(components::addSchemas);

            Content errorBody = new Content().addMediaType("application/json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ErrorResponse")));

            if (openApi.getPaths() == null) return;
            openApi.getPaths().values().forEach(path -> path.readOperations().forEach(operation -> {
                if (operation.getResponses() == null) operation.setResponses(new ApiResponses());
                boolean publicCall = operation.getSecurity() != null && operation.getSecurity().isEmpty();
                boolean hasInput = operation.getRequestBody() != null
                        || (operation.getParameters() != null && !operation.getParameters().isEmpty());
                if (hasInput) addIfMissing(operation, "400", "Invalid input (code VALIDATION_ERROR or INVALID_JSON).", errorBody);
                if (!publicCall) {
                    addIfMissing(operation, "401", "Missing, invalid or expired token (code UNAUTHORIZED).", errorBody);
                    addIfMissing(operation, "403", "The role of the signed-in user may not use this endpoint (code FORBIDDEN).", errorBody);
                }
                addIfMissing(operation, "500", "Unexpected server error (code INTERNAL_ERROR). No internal details are shown.", errorBody);
            }));
        };
    }

    private static void addIfMissing(Operation operation, String status, String description, Content body) {
        if (!operation.getResponses().containsKey(status)) {
            operation.getResponses().addApiResponse(status, new ApiResponse().description(description).content(body));
        }
    }
}
