package com.taskforge.scheduler;

import com.taskforge.deadletter.DeadLetterService;
import com.taskforge.outbox.OutboxService;
import com.taskforge.queue.TaskMessage;
import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.domain.enums.WorkflowRunStatus;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.taskforge.observability.MetricsService;

@Service
public class LeaseRecoveryService {
    private final StepRunRepository stepRepository;
    private final WorkflowRunRepository runRepository;
    private final WorkflowEventRepository eventRepository;
    private final OutboxService outboxService;
    private final DeadLetterService deadLetterService;
    private final Clock clock;
    private final int batchSize;
    private final MetricsService metrics;

    public LeaseRecoveryService(StepRunRepository stepRepository, WorkflowRunRepository runRepository,
            WorkflowEventRepository eventRepository, OutboxService outboxService,
            DeadLetterService deadLetterService, Clock clock,
            @Value("${taskforge.recovery.batch-size:50}") int batchSize, MetricsService metrics) {
        this.stepRepository = stepRepository;
        this.runRepository = runRepository;
        this.eventRepository = eventRepository;
        this.outboxService = outboxService;
        this.deadLetterService = deadLetterService;
        this.clock = clock;
        this.batchSize = batchSize;
        this.metrics = metrics;
    }

    @Transactional
    public int recoverExpired() {
        Instant now = Instant.now(clock);
        List<StepRun> expired = stepRepository.lockExpiredLeases(now, batchSize);
        for (StepRun step : expired) {
            WorkflowRun run = runRepository.findById(step.getWorkflowRunId()).orElseThrow();
            if (run.getStatus() == WorkflowRunStatus.CANCELLED) {
                step.cancel(now);
                continue;
            }
            if (step.getAttemptCount() < step.getMaxAttempts()) {
                step.markRecovered(now);
                eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_RECOVERED",
                        "Expired lease recovered for step " + step.getStepKey(), null, now));
                outboxService.enqueueStep(new TaskMessage(step.getId(), run.getId()));
                metrics.stepRecovered();
            } else {
                step.markDeadLettered("Worker lease expired after final attempt", now);
                run.markFailed(now);
                deadLetterService.create(run.getProjectId(), run.getId(), step.getId(),
                        "LEASE_EXPIRED_ATTEMPTS_EXHAUSTED", "Worker lease expired", now);
                eventRepository.save(WorkflowEvent.create(run.getId(), step.getId(), "STEP_DEAD_LETTERED",
                        "Step dead-lettered after expired lease exhausted attempts", null, now));
                eventRepository.save(WorkflowEvent.create(run.getId(), null, "WORKFLOW_FAILED",
                        "Workflow failed after worker lease expiry", null, now));
            }
        }
        return expired.size();
    }
}
