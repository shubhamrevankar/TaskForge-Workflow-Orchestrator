package com.taskforge.workflows.service;

import com.taskforge.common.exception.NotFoundException;
import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowDefinition;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.domain.WorkflowStepDefinition;
import com.taskforge.workflows.domain.WorkflowVersion;
import com.taskforge.workflows.domain.enums.WorkflowVersionStatus;
import com.taskforge.workflows.repository.StepDefinitionRepository;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowDefinitionRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import com.taskforge.workflows.repository.WorkflowVersionRepository;
import com.taskforge.outbox.OutboxService;
import com.taskforge.queue.TaskMessage;
import com.taskforge.observability.MetricsService;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class WorkflowTriggerTransaction {
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowVersionRepository versionRepository;
    private final StepDefinitionRepository stepDefinitionRepository;
    private final WorkflowRunRepository runRepository;
    private final StepRunRepository stepRunRepository;
    private final WorkflowEventRepository eventRepository;
    private final Clock clock;
    private final OutboxService outboxService;
    private final MetricsService metrics;

    public WorkflowTriggerTransaction(WorkflowDefinitionRepository definitionRepository,
            WorkflowVersionRepository versionRepository, StepDefinitionRepository stepDefinitionRepository,
            WorkflowRunRepository runRepository, StepRunRepository stepRunRepository,
            WorkflowEventRepository eventRepository, Clock clock, OutboxService outboxService,
            MetricsService metrics) {
        this.definitionRepository = definitionRepository;
        this.versionRepository = versionRepository;
        this.stepDefinitionRepository = stepDefinitionRepository;
        this.runRepository = runRepository;
        this.stepRunRepository = stepRunRepository;
        this.eventRepository = eventRepository;
        this.clock = clock;
        this.outboxService = outboxService;
        this.metrics = metrics;
    }

    @Transactional
    public WorkflowRun create(UUID projectId, String workflowKey, String idempotencyKey, JsonNode input) {
        WorkflowDefinition definition = definitionRepository.findByProjectIdAndKey(projectId, workflowKey)
                .orElseThrow(() -> new NotFoundException("Workflow not found"));
        WorkflowVersion version = versionRepository
                .findByWorkflowDefinitionIdAndStatus(definition.getId(), WorkflowVersionStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Active workflow version not found"));
        WorkflowStepDefinition start = stepDefinitionRepository
                .findByWorkflowVersionIdAndStepKey(version.getId(), version.getStartStepKey())
                .orElseThrow(() -> new NotFoundException("Start step not found"));
        Instant now = Instant.now(clock);
        WorkflowRun run = runRepository.save(WorkflowRun.start(
                projectId, definition.getId(), version.getId(), idempotencyKey, input, now));
        int maxAttempts = start.getRetryPolicyJson().get("maxAttempts").intValue();
        StepRun step = stepRunRepository.save(StepRun.queue(
                run.getId(), start.getId(), start.getStepKey(), maxAttempts, input, now));
        eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_STARTED",
                "Workflow " + definition.getKey() + " started", null, now));
        eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_QUEUED",
                "Step " + step.getStepKey() + " queued", null, now));
        outboxService.enqueueStep(new TaskMessage(step.getId(), run.getId()));
        runRepository.flush();
        eventRepository.flush();
        metrics.workflowStarted();
        return run;
    }
}
