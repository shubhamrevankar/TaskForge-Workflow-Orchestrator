package com.taskforge.execution;

import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.domain.WorkflowStepDefinition;
import com.taskforge.workflows.repository.StepDefinitionRepository;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StepExecutionPreparationService {
    private final StepRunRepository stepRepository;
    private final WorkflowRunRepository runRepository;
    private final StepDefinitionRepository definitionRepository;
    private final WorkflowEventRepository eventRepository;
    private final Clock clock;

    public StepExecutionPreparationService(StepRunRepository stepRepository, WorkflowRunRepository runRepository,
            StepDefinitionRepository definitionRepository, WorkflowEventRepository eventRepository, Clock clock) {
        this.stepRepository = stepRepository;
        this.runRepository = runRepository;
        this.definitionRepository = definitionRepository;
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    @Transactional
    public Optional<PreparedStep> prepare(UUID stepRunId, UUID leaseToken) {
        StepRun step = stepRepository.findById(stepRunId).orElseThrow();
        if (!step.canComplete(leaseToken)) return Optional.empty();
        WorkflowRun run = runRepository.findById(step.getWorkflowRunId()).orElseThrow();
        if (run.getStatus() != com.taskforge.workflows.domain.enums.WorkflowRunStatus.RUNNING) {
            return Optional.empty();
        }
        WorkflowStepDefinition definition = definitionRepository.findById(step.getStepDefinitionId()).orElseThrow();
        Instant now = Instant.now(clock);
        eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_STARTED",
                "Step " + step.getStepKey() + " started attempt " + step.getAttemptCount(), null, now));
        return Optional.of(new PreparedStep(run.getId(), step.getId(), leaseToken, definition.getId(),
                step.getStepKey(), definition.getStepType(), run.getInputJson(), step.getInputJson(),
                definition.getConfigJson(), step.getAttemptCount(), definition.getTimeoutSeconds()));
    }
}
