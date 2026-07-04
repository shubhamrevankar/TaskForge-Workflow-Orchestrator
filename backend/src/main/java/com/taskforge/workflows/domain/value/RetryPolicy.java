package com.taskforge.workflows.domain.value;

import com.taskforge.workflows.domain.enums.BackoffType;
import java.util.Objects;

public record RetryPolicy(
        int maxAttempts,
        BackoffType backoffType,
        int initialDelaySeconds,
        int maxDelaySeconds) {

    public RetryPolicy {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        Objects.requireNonNull(backoffType, "backoffType must not be null");
        if (initialDelaySeconds < 0) {
            throw new IllegalArgumentException("initialDelaySeconds cannot be negative");
        }
        if (maxDelaySeconds < initialDelaySeconds) {
            throw new IllegalArgumentException("maxDelaySeconds cannot be less than initialDelaySeconds");
        }
    }
}
