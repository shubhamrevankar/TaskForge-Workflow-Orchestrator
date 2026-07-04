package com.taskforge.common.exception;

import java.time.Instant;
import java.util.List;

public record ApiError(
        String type,
        String code,
        String message,
        int status,
        String path,
        Instant timestamp,
        List<FieldViolation> violations) {

    public record FieldViolation(String field, String message) {}
}
