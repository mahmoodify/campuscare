package com.campuscare.web;

import com.campuscare.dto.ErrorResponse;
import com.campuscare.monitoring.Monitor;
import com.campuscare.service.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every error into the JSON envelope { success: false, error: { code, message, details } }.
 * ResponseEntityExceptionHandler already covers the Spring MVC errors (404, 405, 415, bad parameters ...);
 * handleExceptionInternal below puts them into our envelope.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Monitor monitor;

    public GlobalExceptionHandler(Monitor monitor) {
        this.monitor = monitor;
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(ErrorResponse.of(ex.getCode(), ex.getMessage(), ex.getDetails()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of("FORBIDDEN", "Your role is not allowed to do this."));
    }

    /**
     * A rule of the database was broken, for example two simultaneous requests creating the same open report
     * (the unique index uq_reports_one_open_per_owner_item_issue). The services check the common cases first.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Database constraint violated: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.of("CONFLICT",
                "This conflicts with existing data. If you sent the same report twice, check your reports."));
    }

    /** Last resort: never show internal details to the client. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        monitor.onUnhandledException();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("INTERNAL_ERROR", "Something went wrong on the server. Please try again."));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ErrorResponse body = ErrorResponse.of("INVALID_JSON",
                "The request body is missing, is not valid JSON or contains fields that are not allowed.");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        int status = statusCode.value();
        String code;
        String message;
        switch (status) {
            case 400 -> {
                code = "BAD_REQUEST";
                message = "The request could not be understood.";
            }
            case 404 -> {
                code = "NOT_FOUND";
                message = "The requested resource was not found.";
            }
            case 405 -> {
                code = "METHOD_NOT_ALLOWED";
                message = "This method is not allowed for this resource.";
            }
            case 415 -> {
                code = "UNSUPPORTED_MEDIA_TYPE";
                message = "Send the request body as application/json.";
            }
            default -> {
                code = status >= 500 ? "INTERNAL_ERROR" : "ERROR";
                message = status >= 500 ? "Something went wrong on the server. Please try again." : "The request could not be processed.";
            }
        }
        if (status >= 500) {
            log.error("Server error handled by MVC", ex);
            monitor.onUnhandledException();
        }
        return ResponseEntity.status(statusCode).headers(headers).body(ErrorResponse.of(code, message));
    }
}
