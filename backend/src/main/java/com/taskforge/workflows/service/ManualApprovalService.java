package com.taskforge.workflows.service;

import com.taskforge.common.exception.ConflictException;
import com.taskforge.common.exception.NotFoundException;
import com.taskforge.outbox.OutboxService;
import com.taskforge.queue.TaskMessage;
import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.domain.WorkflowStepDefinition;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import com.taskforge.workflows.repository.StepDefinitionRepository;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
public class ManualApprovalService {
    private final StepRunRepository stepRepository;
    private final WorkflowRunRepository runRepository;
    private final StepDefinitionRepository definitionRepository;
    private final WorkflowEventRepository eventRepository;
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ManualApprovalService(StepRunRepository stepRepository, WorkflowRunRepository runRepository,
            StepDefinitionRepository definitionRepository, WorkflowEventRepository eventRepository,
            OutboxService outboxService, ObjectMapper objectMapper, Clock clock) {
        this.stepRepository = stepRepository;
        this.runRepository = runRepository;
        this.definitionRepository = definitionRepository;
        this.eventRepository = eventRepository;
        this.outboxService = outboxService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UUID projectId(UUID stepRunId) {
        StepRun step = stepRepository.findById(stepRunId)
                .orElseThrow(() -> new NotFoundException("Step run not found"));
        return runRepository.findById(step.getWorkflowRunId()).orElseThrow().getProjectId();
    }

    @Transactional
    public StepRun decide(UUID stepRunId, UUID actorApiKeyId, String comment, boolean approved) {
        StepRun step = stepRepository.findByIdForUpdate(stepRunId)
                .orElseThrow(() -> new NotFoundException("Step run not found"));
        if (step.getStatus() != StepRunStatus.WAITING_FOR_APPROVAL) {
            throw new ConflictException("Step is not waiting for approval");
        }
        WorkflowRun run = runRepository.findById(step.getWorkflowRunId()).orElseThrow();
        WorkflowStepDefinition definition = definitionRepository.findById(step.getStepDefinitionId()).orElseThrow();
        Instant now = Instant.now(clock);
        ObjectNode decision = objectMapper.createObjectNode();
        decision.put("decision", approved ? "APPROVED" : "REJECTED");
        decision.put("actorApiKeyId", actorApiKeyId.toString());
        if (comment != null && !comment.isBlank()) decision.put("comment", comment);

        if (!approved) {
            step.markFailed("Manual approval rejected", now);
            run.markFailed(now);
            eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "APPROVAL_REJECTED",
                    "Manual approval rejected", decision, now));
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_FAILED",
                    "Workflow failed because approval was rejected", null, now));
            return step;
        }

        step.markSucceeded(decision, now);
        eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "APPROVAL_GRANTED",
                "Manual approval granted", decision, now));
        if (definition.getNextStepKey() == null) {
            run.markSucceeded(decision, now);
            eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_SUCCEEDED",
                    "Workflow succeeded after approval", null, now));
            return step;
        }
        WorkflowStepDefinition next = definitionRepository
                .findByWorkflowVersionIdAndStepKey(run.getWorkflowVersionId(), definition.getNextStepKey())
                .orElseThrow();
        int maxAttempts = next.getRetryPolicyJson().get("maxAttempts").intValue();
        StepRun nextRun = stepRepository.save(StepRun.queue(
                run.getId(), next.getId(), next.getStepKey(), maxAttempts, decision, now));
        run.resume(now);
        eventRepository.save(WorkflowEvent.create(run.getId(), nextRun.getId(), "STEP_QUEUED",
                "Step " + nextRun.getStepKey() + " queued after approval", null, now));
        eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_RESUMED",
                "Workflow resumed after approval", null, now));
        outboxService.enqueueStep(new TaskMessage(nextRun.getId(), run.getId()));
        return step;
    }
}
