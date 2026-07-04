package com.taskforge.workers;

import com.taskforge.execution.PreparedStep;
import com.taskforge.execution.StepCompletionService;
import com.taskforge.execution.StepExecutionPreparationService;
import com.taskforge.execution.StepExecutionResult;
import com.taskforge.execution.StepExecutorRegistry;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "taskforge.postgres-worker.enabled", havingValue = "true")
public class PostgresWorkflowWorker {
    private final StepRunDao dao;
    private final StepExecutionPreparationService preparation;
    private final StepExecutorRegistry executors;
    private final StepCompletionService completion;
    private final Duration leaseDuration;
    private final LeaseRenewalService leaseRenewal;
    private final String workerName = "postgres-worker-" + UUID.randomUUID();

    public PostgresWorkflowWorker(StepRunDao dao, StepExecutionPreparationService preparation,
            StepExecutorRegistry executors, StepCompletionService completion,
            LeaseRenewalService leaseRenewal,
            @Value("${taskforge.execution.lease-seconds:120}") long leaseSeconds) {
        this.dao = dao;
        this.preparation = preparation;
        this.executors = executors;
        this.completion = completion;
        this.leaseRenewal = leaseRenewal;
        this.leaseDuration = Duration.ofSeconds(leaseSeconds);
    }

    @Scheduled(fixedDelayString = "${taskforge.postgres-worker.poll-delay-ms:1000}")
    public void poll() { pollOnce(); }

    public boolean pollOnce() {
        Optional<StepRunDao.Lease> lease = dao.tryLeaseNext(workerName, leaseDuration);
        if (lease.isEmpty()) return false;
        executeLease(lease.get());
        return true;
    }

    public boolean processStep(UUID stepRunId, UUID workflowRunId) {
        Optional<StepRunDao.Lease> lease = dao.tryLeaseStep(
                stepRunId, workflowRunId, workerName, leaseDuration);
        if (lease.isEmpty()) return false;
        executeLease(lease.get());
        return true;
    }

    private void executeLease(StepRunDao.Lease lease) {
        Optional<PreparedStep> prepared = preparation.prepare(lease.stepRunId(), lease.leaseToken());
        if (prepared.isEmpty()) return;
        PreparedStep step = prepared.get();
        LeaseRenewalService.Renewal renewal = leaseRenewal.begin(
                step.stepRunId(), step.leaseToken(), workerName, leaseDuration);
        try {
            StepExecutionResult result = executors.get(step.stepType()).execute(step.context());
            completion.complete(step, result);
        } finally {
            renewal.close();
        }
    }
}
