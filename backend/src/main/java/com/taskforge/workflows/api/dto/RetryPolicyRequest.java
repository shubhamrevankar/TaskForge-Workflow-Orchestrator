package com.taskforge.workflows.api.dto;

import com.taskforge.workflows.domain.enums.BackoffType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RetryPolicyRequest(
        @Min(1) @Max(100) int maxAttempts,
        @NotNull BackoffType backoffType,
        @Min(0) @Max(86400) int initialDelaySeconds,
        @Min(0) @Max(86400) int maxDelaySeconds) {}
