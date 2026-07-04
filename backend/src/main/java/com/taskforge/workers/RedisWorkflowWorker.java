package com.taskforge.workers;

import com.taskforge.execution.PreparedStep;
import com.taskforge.execution.StepCompletionService;
import com.taskforge.execution.StepExecutionPreparationService;
import com.taskforge.execution.StepExecutionResult;
import com.taskforge.execution.StepExecutorRegistry;
import com.taskforge.queue.MalformedTaskMessageException;
import com.taskforge.queue.ReceivedTaskMessage;
import com.taskforge.queue.TaskQueue;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "taskforge.queue.worker-enabled", havingValue = "true")
public class RedisWorkflowWorker {
    private static final Logger log = LoggerFactory.getLogger(RedisWorkflowWorker.class);
    private final TaskQueue queue;
    private final StepRunDao dao;
    private final StepExecutionPreparationService preparation;
    private final StepExecutorRegistry executors;
    private final StepCompletionService completion;
    private final Duration leaseDuration;
    private final Duration pollTimeout;
    private final Duration pendingMinimumIdle;
    private final String workerName = "redis-worker-" + UUID.randomUUID();
    private final AtomicBoolean polling = new AtomicBoolean();
    private final AtomicBoolean queueFailureLogged = new AtomicBoolean();
    private final AtomicBoolean stopping = new AtomicBoolean();
    private final LeaseRenewalService leaseRenewal;
    private final WorkerRegistryService registry;

    public RedisWorkflowWorker(TaskQueue queue, StepRunDao dao,
            StepExecutionPreparationService preparation, StepExecutorRegistry executors,
            StepCompletionService completion,
            LeaseRenewalService leaseRenewal, WorkerRegistryService registry,
            @Value("${taskforge.execution.lease-seconds:120}") long leaseSeconds,
            @Value("${taskforge.queue.poll-timeout-ms:1000}") long pollTimeoutMs,
            @Value("${taskforge.queue.pending-min-idle-ms:30000}") long pendingMinIdleMs) {
        this.queue = queue;
        this.dao = dao;
        this.preparation = preparation;
        this.executors = executors;
        this.completion = completion;
        this.leaseRenewal = leaseRenewal;
        this.registry = registry;
        this.leaseDuration = Duration.ofSeconds(leaseSeconds);
        this.pollTimeout = Duration.ofMillis(pollTimeoutMs);
        this.pendingMinimumIdle = Duration.ofMillis(pendingMinIdleMs);
    }

    @Scheduled(fixedDelayString = "${taskforge.queue.worker-loop-delay-ms:25}")
    public void scheduledPoll() {
        if (stopping.get()) return;
        if (!polling.compareAndSet(false, true)) return;
        try {
            processOne();
            queueFailureLogged.set(false);
        } catch (RuntimeException exception) {
            if (!stopping.get() && queueFailureLogged.compareAndSet(false, true)) {
                log.warn("Redis worker polling is temporarily unavailable; polling will continue", exception);
            }
        } finally {
            polling.set(false);
        }
    }

    @EventListener(ContextClosedEvent.class)
    public void stopPolling() {
        stopping.set(true);
    }

    public boolean processOne() {
        registry.heartbeat(workerName, null);
        ReceivedTaskMessage received;
        try {
            Optional<ReceivedTaskMessage> candidate = queue.claimStale(workerName, pendingMinimumIdle);
            if (candidate.isEmpty()) candidate = queue.poll(workerName, pollTimeout);
            if (candidate.isEmpty()) return false;
            received = candidate.get();
        } catch (MalformedTaskMessageException exception) {
            log.warn("Acknowledging malformed Redis task message {}", exception.messageId());
            queue.acknowledge(exception.messageId());
            return true;
        }

        try {
            Optional<StepRunDao.Lease> lease = dao.tryLeaseStep(
                    received.taskMessage().stepRunId(), received.taskMessage().workflowRunId(),
                    workerName, leaseDuration);
            if (lease.isEmpty()) {
                queue.acknowledge(received.messageId());
                return true;
            }
            Optional<PreparedStep> prepared = preparation.prepare(lease.get().stepRunId(), lease.get().leaseToken());
            if (prepared.isEmpty()) {
                queue.acknowledge(received.messageId());
                return true;
            }
            PreparedStep step = prepared.get();
            registry.heartbeat(workerName, step.stepRunId());
            LeaseRenewalService.Renewal renewal = leaseRenewal.begin(
                    step.stepRunId(), step.leaseToken(), workerName, leaseDuration);
            try {
                StepExecutionResult result = executors.get(step.stepType()).execute(step.context());
                completion.complete(step, result);
            } finally {
                renewal.close();
                registry.heartbeat(workerName, null);
            }
            queue.acknowledge(received.messageId());
            return true;
        } catch (RuntimeException exception) {
            log.error("Task message {} was not acknowledged because durable handling failed",
                    received.messageId(), exception);
            return true;
        }
    }
}
