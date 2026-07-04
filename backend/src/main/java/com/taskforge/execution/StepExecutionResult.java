package com.taskforge.execution;

import tools.jackson.databind.JsonNode;

public record StepExecutionResult(Outcome outcome, JsonNode output, String errorMessage,
        boolean retryable, Long delaySeconds) {
    public enum Outcome { SUCCESS, FAILURE, DELAY, WAITING_FOR_APPROVAL }

    public boolean success() { return outcome == Outcome.SUCCESS; }

    public static StepExecutionResult success(JsonNode output) {
        return new StepExecutionResult(Outcome.SUCCESS, output, null, false, null);
    }

    public static StepExecutionResult failure(String errorMessage) {
        return new StepExecutionResult(Outcome.FAILURE, null, errorMessage, true, null);
    }

    public static StepExecutionResult permanentFailure(String errorMessage) {
        return new StepExecutionResult(Outcome.FAILURE, null, errorMessage, false, null);
    }

    public static StepExecutionResult delay(long seconds) {
        return new StepExecutionResult(Outcome.DELAY, null, null, false, seconds);
    }

    public static StepExecutionResult waitingForApproval() {
        return new StepExecutionResult(Outcome.WAITING_FOR_APPROVAL, null, null, false, null);
    }
}
