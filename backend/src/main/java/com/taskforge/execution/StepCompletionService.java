package com.taskforge.execution;

import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.domain.WorkflowStepDefinition;
import com.taskforge.workflows.domain.enums.WorkflowRunStatus;
import com.taskforge.workflows.repository.StepDefinitionRepository;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.taskforge.outbox.OutboxService;
import com.taskforge.queue.TaskMessage;

@Service
public class StepCompletionService {
    private final StepRunRepository stepRepository;
    private final WorkflowRunRepository runRepository;
    private final StepDefinitionRepository definitionRepository;
    private final WorkflowEventRepository eventRepository;
    private final Clock clock;
    private final OutboxService outboxService;

    public StepCompletionService(StepRunRepository stepRepository, WorkflowRunRepository runRepository,
            StepDefinitionRepository definitionRepository, WorkflowEventRepository eventRepository, Clock clock,
            OutboxService outboxService) {
        this.stepRepository = stepRepository;
        this.runRepository = runRepository;
        this.definitionRepository = definitionRepository;
        this.eventRepository = eventRepository;
        this.clock = clock;
        this.outboxService = outboxService;
    }

    @Transactional
    public boolean complete(PreparedStep prepared, StepExecutionResult result) {
        StepRun step = stepRepository.findById(prepared.stepRunId()).orElseThrow();
        WorkflowRun run = runRepository.findById(prepared.workflowRunId()).orElseThrow();
        if (!step.canComplete(prepared.leaseToken()) || run.getStatus() != WorkflowRunStatus.RUNNING) {
            return false;
        }
        WorkflowStepDefinition definition = definitionRepository.findById(prepared.stepDefinitionId()).orElseThrow();
        Instant now = Instant.now(clock);
        if (!result.success()) {
            step.markFailed(result.errorMessage(), now);
            run.markFailed(now);
            eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_FAILED",
                    "Step " + step.getStepKey() + " failed: " + result.errorMessage(), null, now));
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_FAILED",
                    "Workflow failed at step " + step.getStepKey(), null, now));
            return true;
        }

        step.markSucceeded(result.output(), now);
        eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_SUCCEEDED",
                "Step " + step.getStepKey() + " succeeded", null, now));
        if (definition.getNextStepKey() == null) {
            run.markSucceeded(result.output(), now);
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_SUCCEEDED",
                    "Workflow succeeded", null, now));
            return true;
        }

        WorkflowStepDefinition next = definitionRepository
                .findByWorkflowVersionIdAndStepKey(run.getWorkflowVersionId(), definition.getNextStepKey())
                .orElseThrow();
        int maxAttempts = next.getRetryPolicyJson().get("maxAttempts").intValue();
        StepRun nextRun = stepRepository.save(StepRun.queue(
                run.getId(), next.getId(), next.getStepKey(), maxAttempts, result.output(), now));
        eventRepository.save(WorkflowEvent.create(run.getId(), nextRun.getId(), "STEP_QUEUED",
                "Step " + nextRun.getStepKey() + " queued", null, now));
        outboxService.enqueueStep(new TaskMessage(nextRun.getId(), run.getId()));
        return true;
    }
}
