package com.taskforge.workflows.service;

import com.taskforge.common.exception.ConflictException;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import com.taskforge.workflows.domain.enums.WorkflowRunStatus;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class StateTransitionService {
    private static final Map<WorkflowRunStatus, Set<WorkflowRunStatus>> WORKFLOW_TRANSITIONS =
            workflowTransitions();
    private static final Map<StepRunStatus, Set<StepRunStatus>> STEP_TRANSITIONS = stepTransitions();

    public void validateWorkflowTransition(WorkflowRunStatus from, WorkflowRunStatus to) {
        validate("workflow run", from, to, WORKFLOW_TRANSITIONS);
    }

    public void validateStepTransition(StepRunStatus from, StepRunStatus to) {
        validate("step run", from, to, STEP_TRANSITIONS);
    }

    private <S extends Enum<S>> void validate(String aggregate, S from, S to, Map<S, Set<S>> allowed) {
        if (!allowed.getOrDefault(from, Set.of()).contains(to)) {
            throw new ConflictException(
                    "Invalid " + aggregate + " state transition from " + from + " to " + to);
        }
    }

    private static Map<WorkflowRunStatus, Set<WorkflowRunStatus>> workflowTransitions() {
        Map<WorkflowRunStatus, Set<WorkflowRunStatus>> transitions =
                new EnumMap<>(WorkflowRunStatus.class);
        transitions.put(WorkflowRunStatus.PENDING, EnumSet.of(WorkflowRunStatus.RUNNING, WorkflowRunStatus.CANCELLED));
        transitions.put(
                WorkflowRunStatus.RUNNING,
                EnumSet.of(
                        WorkflowRunStatus.WAITING,
                        WorkflowRunStatus.SUCCEEDED,
                        WorkflowRunStatus.FAILED,
                        WorkflowRunStatus.CANCELLED,
                        WorkflowRunStatus.TIMED_OUT));
        transitions.put(
                WorkflowRunStatus.WAITING,
                EnumSet.of(
                        WorkflowRunStatus.RUNNING,
                        WorkflowRunStatus.FAILED,
                        WorkflowRunStatus.CANCELLED,
                        WorkflowRunStatus.TIMED_OUT));
        transitions.put(WorkflowRunStatus.FAILED, EnumSet.of(WorkflowRunStatus.RUNNING));
        return Map.copyOf(transitions);
    }

    private static Map<StepRunStatus, Set<StepRunStatus>> stepTransitions() {
        Map<StepRunStatus, Set<StepRunStatus>> transitions = new EnumMap<>(StepRunStatus.class);
        transitions.put(StepRunStatus.PENDING, EnumSet.of(StepRunStatus.QUEUED, StepRunStatus.CANCELLED));
        transitions.put(StepRunStatus.QUEUED, EnumSet.of(StepRunStatus.RUNNING, StepRunStatus.CANCELLED));
        transitions.put(
                StepRunStatus.RUNNING,
                EnumSet.of(
                        StepRunStatus.SUCCEEDED,
                        StepRunStatus.FAILED,
                        StepRunStatus.RETRY_SCHEDULED,
                        StepRunStatus.WAITING_FOR_APPROVAL,
                        StepRunStatus.DEAD_LETTERED,
                        StepRunStatus.CANCELLED));
        transitions.put(StepRunStatus.RETRY_SCHEDULED, EnumSet.of(StepRunStatus.QUEUED, StepRunStatus.CANCELLED));
        transitions.put(
                StepRunStatus.WAITING_FOR_APPROVAL,
                EnumSet.of(StepRunStatus.QUEUED, StepRunStatus.SUCCEEDED, StepRunStatus.FAILED, StepRunStatus.CANCELLED));
        return Map.copyOf(transitions);
    }
}
