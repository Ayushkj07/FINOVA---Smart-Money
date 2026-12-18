package com.finova.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception raised when a real Google Gemini API call is disabled, misconfigured,
 * rate-limited, timed out, or returns an error/malformed response.
 */
public class GeminiIntegrationException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String errorCode;

    public GeminiIntegrationException(HttpStatus httpStatus, String errorCode, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public GeminiIntegrationException(HttpStatus httpStatus, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
