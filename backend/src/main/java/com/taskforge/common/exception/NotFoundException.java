package com.taskforge.common.exception;

import java.io.Serial;
import org.springframework.http.HttpStatus;

public final class NotFoundException extends ApiException {
    @Serial
    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "not_found", message);
    }
}
