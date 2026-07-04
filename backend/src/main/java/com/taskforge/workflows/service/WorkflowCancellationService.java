package com.taskforge.workflows.service;

import com.taskforge.common.exception.ConflictException;
import com.taskforge.common.exception.NotFoundException;
import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import com.taskforge.workflows.domain.enums.WorkflowRunStatus;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowCancellationService {
    private static final EnumSet<StepRunStatus> CANCELLABLE_STEPS = EnumSet.of(
            StepRunStatus.PENDING, StepRunStatus.QUEUED, StepRunStatus.RUNNING,
            StepRunStatus.RETRY_SCHEDULED, StepRunStatus.WAITING_FOR_APPROVAL);
    private final WorkflowRunRepository runRepository;
    private final StepRunRepository stepRepository;
    private final WorkflowEventRepository eventRepository;
    private final Clock clock;

    public WorkflowCancellationService(WorkflowRunRepository runRepository,
            StepRunRepository stepRepository, WorkflowEventRepository eventRepository, Clock clock) {
        this.runRepository = runRepository;
        this.stepRepository = stepRepository;
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    @Transactional
    public WorkflowRun cancel(UUID runId) {
        WorkflowRun run = runRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Workflow run not found"));
        if (run.getStatus() == WorkflowRunStatus.CANCELLED) return run;
        if (run.getStatus() == WorkflowRunStatus.SUCCEEDED
                || run.getStatus() == WorkflowRunStatus.FAILED
                || run.getStatus() == WorkflowRunStatus.TIMED_OUT) {
            throw new ConflictException("Terminal workflow run cannot be cancelled");
        }
        Instant now = Instant.now(clock);
        for (StepRun step : stepRepository.findAllByWorkflowRunIdAndStatusIn(runId, CANCELLABLE_STEPS)) {
            step.cancel(now);
            eventRepository.save(WorkflowEvent.create(runId, step.getId(), "STEP_CANCELLED",
                    "Step " + step.getStepKey() + " cancelled", null, now));
        }
        run.cancel(now);
        eventRepository.save(WorkflowEvent.create(runId, null, "WORKFLOW_CANCELLED",
                "Workflow cancelled", null, now));
        return run;
    }
}
