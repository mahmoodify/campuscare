package com.campuscare.ai;

/** A call to the AI service failed, or returned something that cannot be used. */
public class AiCallException extends RuntimeException {

    public enum Kind { TIMEOUT, NETWORK, HTTP_ERROR, REFUSED, INCOMPLETE, BAD_RESPONSE, INVALID_OUTPUT }

    private final Kind kind;
    private final int httpStatus;

    public AiCallException(Kind kind, String message) {
        this(kind, 0, message, null);
    }

    public AiCallException(Kind kind, int httpStatus, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
        this.httpStatus = httpStatus;
    }

    public Kind kind() { return kind; }
    public int httpStatus() { return httpStatus; }

    /** Worth trying again: the service was busy, slow or unreachable. A wrong answer or a refusal is not. */
    public boolean isRetryable() {
        return switch (kind) {
            case TIMEOUT, NETWORK -> true;
            case HTTP_ERROR -> httpStatus == 429 || httpStatus >= 500;
            default -> false;
        };
    }
}
