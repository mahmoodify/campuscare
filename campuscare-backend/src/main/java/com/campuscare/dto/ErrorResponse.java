package com.campuscare.dto;

import java.util.List;

/** Error envelope: { success: false, error: { code, message, details } }. */
public record ErrorResponse(boolean success, ErrorBody error) {

    public record ErrorBody(String code, String message, List<FieldIssue> details) {}

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(false, new ErrorBody(code, message, List.of()));
    }

    public static ErrorResponse of(String code, String message, List<FieldIssue> details) {
        return new ErrorResponse(false, new ErrorBody(code, message, details));
    }
}
