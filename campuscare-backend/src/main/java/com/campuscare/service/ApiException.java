package com.campuscare.service;

import com.campuscare.dto.FieldIssue;
import java.util.List;
import org.springframework.http.HttpStatus;

/** An error that is reported to the client with a fixed status and code (see docs/API_CONTRACT.md). */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final List<FieldIssue> details;

    public ApiException(HttpStatus status, String code, String message, List<FieldIssue> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
    public List<FieldIssue> getDetails() { return details; }

    public static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Your session has expired. Please sign in again.", List.of());
    }

    public static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Wrong email or password.", List.of());
    }

    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Your role is not allowed to do this.", List.of());
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message, List.of());
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "CONFLICT", message, List.of());
    }

    public static ApiException validation(List<FieldIssue> issues) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "The request contains invalid or missing fields.", issues);
    }

    public static ApiException validation(String field, String message) {
        return validation(List.of(new FieldIssue(field, message)));
    }
}
