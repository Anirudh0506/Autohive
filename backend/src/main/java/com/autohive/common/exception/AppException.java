package com.autohive.common.exception;

import com.autohive.common.api.ApiError.FieldIssue;
import java.util.List;

/** Business exception carrying a stable machine-readable {@link ErrorCode}. */
public class AppException extends RuntimeException {

    private final ErrorCode code;
    private final transient List<FieldIssue> details;

    public AppException(ErrorCode code, String message) {
        this(code, message, List.of());
    }

    public AppException(ErrorCode code, String message, List<FieldIssue> details) {
        super(message);
        this.code = code;
        this.details = details;
    }

    public ErrorCode code() {
        return code;
    }

    public List<FieldIssue> details() {
        return details;
    }

    public static AppException notFound(String what) {
        return new AppException(ErrorCode.NOT_FOUND, what + " not found");
    }

    public static AppException forbidden(String message) {
        return new AppException(ErrorCode.FORBIDDEN, message);
    }

    public static AppException conflict(String message) {
        return new AppException(ErrorCode.CONFLICT, message);
    }

    public static AppException fieldError(String field, String message) {
        return new AppException(
                ErrorCode.VALIDATION_FAILED, "Validation failed", List.of(new FieldIssue(field, message)));
    }
}
