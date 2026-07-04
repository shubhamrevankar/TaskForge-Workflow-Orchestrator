package com.taskforge.common.exception;

import java.io.Serial;
import org.springframework.http.HttpStatus;

public final class ConflictException extends ApiException {
    @Serial
    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "conflict", message);
    }
}
