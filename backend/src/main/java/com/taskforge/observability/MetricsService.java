package com.taskforge.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class MetricsService {
    private final Counter workflowsStarted;
    private final Counter workflowsSucceeded;
    private final Counter workflowsFailed;
    private final Counter stepsSucceeded;
    private final Counter stepsFailed;
    private final Counter retriesScheduled;
    private final Counter stepsRecovered;
    private final Counter queuePublished;
    private final Counter outboxPublishFailed;
    private final Timer stepDuration;

    public MetricsService(MeterRegistry registry) {
        workflowsStarted = registry.counter("taskforge.workflow.runs.started");
        workflowsSucceeded = registry.counter("taskforge.workflow.runs.succeeded");
        workflowsFailed = registry.counter("taskforge.workflow.runs.failed");
        stepsSucceeded = registry.counter("taskforge.step.runs.succeeded");
        stepsFailed = registry.counter("taskforge.step.runs.failed");
        retriesScheduled = registry.counter("taskforge.step.runs.retried");
        stepsRecovered = registry.counter("taskforge.step.runs.recovered");
        queuePublished = registry.counter("taskforge.queue.published");
        outboxPublishFailed = registry.counter("taskforge.outbox.publish.failed");
        stepDuration = registry.timer("taskforge.step.duration");
    }

    public void workflowStarted() { workflowsStarted.increment(); }
    public void workflowSucceeded() { workflowsSucceeded.increment(); }
    public void workflowFailed() { workflowsFailed.increment(); }
    public void stepSucceeded(Instant startedAt, Instant completedAt) {
        stepsSucceeded.increment(); recordDuration(startedAt, completedAt);
    }
    public void stepFailed(Instant startedAt, Instant completedAt) {
        stepsFailed.increment(); recordDuration(startedAt, completedAt);
    }
    public void retryScheduled() { retriesScheduled.increment(); }
    public void stepRecovered() { stepsRecovered.increment(); }
    public void queuePublished() { queuePublished.increment(); }
    public void outboxPublishFailed() { outboxPublishFailed.increment(); }

    private void recordDuration(Instant startedAt, Instant completedAt) {
        if (startedAt != null && completedAt != null && !completedAt.isBefore(startedAt)) {
            stepDuration.record(Duration.between(startedAt, completedAt));
        }
    }
}
