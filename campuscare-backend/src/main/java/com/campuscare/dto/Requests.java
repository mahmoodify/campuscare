package com.campuscare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Request bodies. Fields are plain strings so the services can give friendly validation messages. */
public final class Requests {
    private Requests() {}

    public record Login(
            @Schema(example = "student.a@campus.edu") String email,
            @Schema(example = "campus123") String password) {}

    public record Report(
            @Schema(description = "Id of an inventory item (GET /inventory-items)", example = "2") String inventoryItemId,
            @Schema(description = "BROKEN or MISSING", example = "BROKEN") String issueType,
            @Schema(description = "Optional note, 3 to 200 characters (or leave it out)", example = "The emergency exit sign is not lit.") String comment) {}

    public record Status(
            @Schema(description = "The next status: IN_PROGRESS or RESOLVED", example = "IN_PROGRESS") String status) {}

    public record PushToken(
            @Schema(example = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]") String token) {}

    public record AiSimulation(
            @Schema(description = "true = pretend the AI is down, false = back to normal", example = "true") Boolean down) {}
}
