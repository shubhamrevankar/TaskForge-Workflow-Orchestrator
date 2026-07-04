package com.taskforge.scheduler;

import com.taskforge.outbox.OutboxService;
import com.taskforge.queue.TaskMessage;
import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetryScheduleService {
    private final StepRunRepository stepRepository;
    private final WorkflowEventRepository eventRepository;
    private final OutboxService outboxService;
    private final Clock clock;
    private final int batchSize;

    public RetryScheduleService(StepRunRepository stepRepository, WorkflowEventRepository eventRepository,
            OutboxService outboxService, Clock clock,
            @Value("${taskforge.retry.batch-size:50}") int batchSize) {
        this.stepRepository = stepRepository;
        this.eventRepository = eventRepository;
        this.outboxService = outboxService;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Transactional
    public int requeueDue() {
        Instant now = Instant.now(clock);
        List<StepRun> due = stepRepository.lockDueRetries(now, batchSize);
        for (StepRun step : due) {
            step.markQueued(now);
            eventRepository.save(WorkflowEvent.create(step.getWorkflowRunId(), step.getId(), "STEP_REQUEUED",
                    "Step " + step.getStepKey() + " requeued for retry", null, now));
            outboxService.enqueueStep(new TaskMessage(step.getId(), step.getWorkflowRunId()));
        }
        return due.size();
    }
}
