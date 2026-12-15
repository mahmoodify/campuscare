package com.campuscare.service;

/** Thrown by a TriageService when it cannot produce a priority right now (FR-11). */
public class TriageUnavailableException extends RuntimeException {
    public TriageUnavailableException(String message) {
        super(message);
    }

    public TriageUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
