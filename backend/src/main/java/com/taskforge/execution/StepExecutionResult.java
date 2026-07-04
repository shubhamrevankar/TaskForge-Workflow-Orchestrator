package com.taskforge.execution;

import tools.jackson.databind.JsonNode;

public record StepExecutionResult(boolean success, JsonNode output, String errorMessage) {
    public static StepExecutionResult success(JsonNode output) {
        return new StepExecutionResult(true, output, null);
    }

    public static StepExecutionResult failure(String errorMessage) {
        return new StepExecutionResult(false, null, errorMessage);
    }
}
