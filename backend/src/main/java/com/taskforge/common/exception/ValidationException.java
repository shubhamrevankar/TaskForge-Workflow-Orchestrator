package com.taskforge.common.exception;

import java.io.Serial;
import org.springframework.http.HttpStatus;

public final class ValidationException extends ApiException {
    @Serial
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(HttpStatus.BAD_REQUEST, "validation_failed", message);
    }
}
