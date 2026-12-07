package com.autohive.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** Standard error envelope: {@code {"success":false,"error":{...}}}. */
public record ApiError(boolean success, Body error) {

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public record Body(String code, String message, List<FieldIssue> details, String traceId) {}

    public record FieldIssue(String field, String message) {}

    public static ApiError of(String code, String message, List<FieldIssue> details, String traceId) {
        return new ApiError(false, new Body(code, message, details, traceId));
    }
}
