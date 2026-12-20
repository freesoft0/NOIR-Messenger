package it.octogram.android.noir.api;

/**
 * Typed exception raised by NOIR AI Backend API implementations.
 */
public class NoirAiException extends Exception {

    public enum ErrorCode {
        UNCONFIGURED,
        INVALID_URL,
        NETWORK,
        TIMEOUT,
        UNAUTHORIZED,
        HTTP,
        PARSE,
        CANCELLED
    }

    private final ErrorCode code;
    private final int httpStatus;

    public NoirAiException(ErrorCode code, String message) {
        this(code, -1, message, null);
    }

    public NoirAiException(ErrorCode code, String message, Throwable cause) {
        this(code, -1, message, cause);
    }

    public NoirAiException(ErrorCode code, int httpStatus, String message) {
        this(code, httpStatus, message, null);
    }

    public NoirAiException(ErrorCode code, int httpStatus, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public ErrorCode getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
