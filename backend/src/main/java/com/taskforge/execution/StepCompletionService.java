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
import com.taskforge.deadletter.DeadLetterService;
import com.taskforge.workflows.domain.enums.BackoffType;
import com.taskforge.workflows.domain.value.RetryPolicy;
import com.taskforge.workflows.service.RetryPolicyService;
import com.taskforge.observability.MetricsService;

@Service
public class StepCompletionService {
    private final StepRunRepository stepRepository;
    private final WorkflowRunRepository runRepository;
    private final StepDefinitionRepository definitionRepository;
    private final WorkflowEventRepository eventRepository;
    private final Clock clock;
    private final OutboxService outboxService;
    private final RetryPolicyService retryPolicyService;
    private final DeadLetterService deadLetterService;
    private final MetricsService metrics;

    public StepCompletionService(StepRunRepository stepRepository, WorkflowRunRepository runRepository,
            StepDefinitionRepository definitionRepository, WorkflowEventRepository eventRepository, Clock clock,
            OutboxService outboxService, RetryPolicyService retryPolicyService,
            DeadLetterService deadLetterService, MetricsService metrics) {
        this.stepRepository = stepRepository;
        this.runRepository = runRepository;
        this.definitionRepository = definitionRepository;
        this.eventRepository = eventRepository;
        this.clock = clock;
        this.outboxService = outboxService;
        this.retryPolicyService = retryPolicyService;
        this.deadLetterService = deadLetterService;
        this.metrics = metrics;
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
        if (result.outcome() == StepExecutionResult.Outcome.WAITING_FOR_APPROVAL) {
            step.markWaitingForApproval(now);
            run.markWaiting(now);
            eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "APPROVAL_REQUESTED",
                    "Step " + step.getStepKey() + " is waiting for approval", null, now));
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_WAITING",
                    "Workflow is waiting for manual approval", null, now));
            return true;
        }
        if (result.outcome() == StepExecutionResult.Outcome.DELAY) {
            step.markSucceeded(step.getInputJson(), now);
            WorkflowStepDefinition next = definitionRepository
                    .findByWorkflowVersionIdAndStepKey(run.getWorkflowVersionId(), definition.getNextStepKey())
                    .orElseThrow();
            int maxAttempts = next.getRetryPolicyJson().get("maxAttempts").intValue();
            Instant dueAt = now.plusSeconds(result.delaySeconds());
            StepRun delayed = stepRepository.save(StepRun.schedule(run.getId(), next.getId(), next.getStepKey(),
                    maxAttempts, step.getInputJson(), dueAt, now));
            run.markWaiting(now);
            eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "DELAY_SCHEDULED",
                    "Delay step completed; next step is due at " + dueAt, null, now));
            eventRepository.save(WorkflowEvent.create(run.getId(), delayed.getId(), "STEP_DELAYED",
                    "Step " + delayed.getStepKey() + " delayed until " + dueAt, null, now));
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_WAITING",
                    "Workflow is waiting for delay", null, now));
            return true;
        }
        if (!result.success()) {
            RetryPolicy policy = retryPolicy(definition);
            if (retryPolicyService.shouldRetry(step.getAttemptCount(), policy, result.retryable())) {
                Instant retryAt = retryPolicyService.calculateNextRetryAt(now, step.getAttemptCount(), policy);
                step.markRetryScheduled(result.errorMessage(), retryAt, now);
                eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_RETRY_SCHEDULED",
                        "Step " + step.getStepKey() + " retry scheduled at " + retryAt, null, now));
                metrics.retryScheduled();
                return true;
            }
            step.markDeadLettered(result.errorMessage(), now);
            run.markFailed(now);
            deadLetterService.create(run.getProjectId(), run.getId(), step.getId(),
                    result.retryable() ? "RETRIES_EXHAUSTED" : "PERMANENT_FAILURE",
                    result.errorMessage(), now);
            eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_DEAD_LETTERED",
                    "Step " + step.getStepKey() + " dead-lettered: " + result.errorMessage(), null, now));
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_FAILED",
                    "Workflow failed at step " + step.getStepKey(), null, now));
            metrics.stepFailed(step.getStartedAt(), now);
            metrics.workflowFailed();
            return true;
        }

        step.markSucceeded(result.output(), now);
        eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_SUCCEEDED",
                "Step " + step.getStepKey() + " succeeded", null, now));
        metrics.stepSucceeded(step.getStartedAt(), now);
        if (definition.getNextStepKey() == null) {
            run.markSucceeded(result.output(), now);
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_SUCCEEDED",
                    "Workflow succeeded", null, now));
            metrics.workflowSucceeded();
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

    private RetryPolicy retryPolicy(WorkflowStepDefinition definition) {
        var json = definition.getRetryPolicyJson();
        return new RetryPolicy(json.get("maxAttempts").intValue(),
                BackoffType.valueOf(json.get("backoffType").stringValue()),
                json.get("initialDelaySeconds").intValue(), json.get("maxDelaySeconds").intValue());
    }
}
