package com.taskforge.execution;

import tools.jackson.databind.JsonNode;

public record StepExecutionResult(boolean success, JsonNode output, String errorMessage, boolean retryable) {
    public static StepExecutionResult success(JsonNode output) {
        return new StepExecutionResult(true, output, null, false);
    }

    public static StepExecutionResult failure(String errorMessage) {
        return new StepExecutionResult(false, null, errorMessage, true);
    }

    public static StepExecutionResult permanentFailure(String errorMessage) {
        return new StepExecutionResult(false, null, errorMessage, false);
    }
}
