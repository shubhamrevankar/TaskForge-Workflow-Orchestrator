package com.taskforge.workflows.api.dto;

import com.taskforge.workflows.domain.StepRun;
import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record StepRunResponse(UUID id, String stepKey, String status, int attemptCount,
        int maxAttempts, JsonNode input, JsonNode output, String errorMessage,
        Instant nextRetryAt, Instant startedAt, Instant completedAt) {
    public static StepRunResponse from(StepRun step) {
        return new StepRunResponse(step.getId(), step.getStepKey(), step.getStatus().name(),
                step.getAttemptCount(), step.getMaxAttempts(), step.getInputJson(), step.getOutputJson(),
                step.getErrorMessage(), step.getNextRetryAt(), step.getStartedAt(), step.getCompletedAt());
    }
}
