package com.taskforge.deadletter;

import com.taskforge.common.exception.ConflictException;
import com.taskforge.common.exception.NotFoundException;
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
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeadLetterReplayService {
    private final DeadLetterRepository deadRepository;
    private final StepRunRepository stepRepository;
    private final WorkflowRunRepository runRepository;
    private final WorkflowEventRepository eventRepository;
    private final OutboxService outboxService;
    private final Clock clock;

    public DeadLetterReplayService(DeadLetterRepository deadRepository, StepRunRepository stepRepository,
            WorkflowRunRepository runRepository, WorkflowEventRepository eventRepository,
            OutboxService outboxService, Clock clock) {
        this.deadRepository = deadRepository;
        this.stepRepository = stepRepository;
        this.runRepository = runRepository;
        this.eventRepository = eventRepository;
        this.outboxService = outboxService;
        this.clock = clock;
    }

    @Transactional
    public StepRun replay(UUID deadLetterId) {
        DeadLetterStep dead = deadRepository.findByIdForUpdate(deadLetterId)
                .orElseThrow(() -> new NotFoundException("Dead-letter step not found"));
        if (dead.isReplayed()) throw new ConflictException("Dead-letter step has already been replayed");
        WorkflowRun run = runRepository.findById(dead.getWorkflowRunId()).orElseThrow();
        if (run.getStatus() != WorkflowRunStatus.FAILED) {
            throw new ConflictException("Only a failed workflow can be replayed");
        }
        StepRun original = stepRepository.findById(dead.getStepRunId()).orElseThrow();
        Instant now = Instant.now(clock);
        StepRun replay = stepRepository.save(StepRun.queue(run.getId(), original.getStepDefinitionId(),
                original.getStepKey(), original.getMaxAttempts(), original.getInputJson(), now));
        dead.markReplayed(replay.getId(), now);
        run.resume(now);
        eventRepository.save(WorkflowEvent.create(run.getId(), replay.getId(), "STEP_REPLAYED",
                "Dead-lettered step " + original.getStepKey() + " replayed", null, now));
        eventRepository.save(WorkflowEvent.create(run.getId(), replay.getId(), "STEP_QUEUED",
                "Step " + replay.getStepKey() + " queued after replay", null, now));
        outboxService.enqueueStep(new TaskMessage(replay.getId(), run.getId()));
        return replay;
    }
}
