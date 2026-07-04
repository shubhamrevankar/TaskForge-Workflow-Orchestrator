package com.taskforge.execution;

import com.taskforge.workflows.domain.enums.StepType;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record PreparedStep(UUID workflowRunId, UUID stepRunId, UUID leaseToken,
        UUID stepDefinitionId, String stepKey, StepType stepType, JsonNode workflowInput,
        JsonNode stepInput, JsonNode config, int attemptCount, int timeoutSeconds) {
    public StepExecutionContext context() {
        return new StepExecutionContext(workflowRunId, stepRunId, stepKey, workflowInput,
                stepInput, config, attemptCount, timeoutSeconds);
    }
}
