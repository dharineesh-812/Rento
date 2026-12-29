package com.rento.auth.api;

import java.util.List;

public record ApiError(
        String code,
        String message,
        int status,
        String traceId,
        List<FieldViolation> fieldErrors
) {
    public record FieldViolation(String field, String message) {
    }
}
