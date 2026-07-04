package com.taskforge.workflows.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.taskforge.common.exception.ConflictException;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import com.taskforge.workflows.domain.enums.WorkflowRunStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StateTransitionServiceTest {
    private final StateTransitionService service = new StateTransitionService();

    @Test
    void acceptsEverySupportedWorkflowTransition() {
        Set<String> supported = Set.of(
                "PENDING:RUNNING", "PENDING:CANCELLED", "RUNNING:WAITING", "RUNNING:SUCCEEDED",
                "RUNNING:FAILED", "RUNNING:CANCELLED", "RUNNING:TIMED_OUT", "WAITING:RUNNING",
                "WAITING:FAILED", "WAITING:CANCELLED", "WAITING:TIMED_OUT", "FAILED:RUNNING");

        for (WorkflowRunStatus from : WorkflowRunStatus.values()) {
            for (WorkflowRunStatus to : WorkflowRunStatus.values()) {
                if (supported.contains(from + ":" + to)) {
                    assertDoesNotThrow(() -> service.validateWorkflowTransition(from, to));
                } else {
                    assertThrows(ConflictException.class, () -> service.validateWorkflowTransition(from, to));
                }
            }
        }
    }

    @Test
    void acceptsEverySupportedStepTransition() {
        Set<String> supported = Set.of(
                "PENDING:QUEUED", "PENDING:CANCELLED", "QUEUED:RUNNING", "QUEUED:CANCELLED",
                "RUNNING:SUCCEEDED", "RUNNING:FAILED", "RUNNING:RETRY_SCHEDULED",
                "RUNNING:WAITING_FOR_APPROVAL", "RUNNING:DEAD_LETTERED", "RUNNING:CANCELLED",
                "RETRY_SCHEDULED:QUEUED", "RETRY_SCHEDULED:CANCELLED",
                "WAITING_FOR_APPROVAL:QUEUED", "WAITING_FOR_APPROVAL:SUCCEEDED",
                "WAITING_FOR_APPROVAL:FAILED", "WAITING_FOR_APPROVAL:CANCELLED");

        for (StepRunStatus from : StepRunStatus.values()) {
            for (StepRunStatus to : StepRunStatus.values()) {
                if (supported.contains(from + ":" + to)) {
                    assertDoesNotThrow(() -> service.validateStepTransition(from, to));
                } else {
                    assertThrows(ConflictException.class, () -> service.validateStepTransition(from, to));
                }
            }
        }
    }
}
