package com.taskforge.execution;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record StepExecutionContext(UUID workflowRunId, UUID stepRunId, String stepKey,
        JsonNode workflowInput, JsonNode stepInput, JsonNode stepConfig,
        int attemptCount, int timeoutSeconds) {}
