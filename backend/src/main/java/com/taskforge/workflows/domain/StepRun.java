package com.taskforge.workflows.domain;

import com.taskforge.workflows.domain.enums.StepRunStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;

@Entity
@Table(name = "step_runs")
public class StepRun {
    @Id private UUID id;
    @Column(name = "workflow_run_id", nullable = false) private UUID workflowRunId;
    @Column(name = "step_definition_id", nullable = false) private UUID stepDefinitionId;
    @Column(name = "step_key", nullable = false) private String stepKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private StepRunStatus status;
    @Column(name = "attempt_count", nullable = false) private int attemptCount;
    @Column(name = "max_attempts", nullable = false) private int maxAttempts;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "input_json", columnDefinition = "jsonb") private JsonNode inputJson;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "output_json", columnDefinition = "jsonb") private JsonNode outputJson;
    @Column(name = "error_message") private String errorMessage;
    @Column(name = "available_at", nullable = false) private Instant availableAt;
    @Column(name = "next_retry_at") private Instant nextRetryAt;
    @Column(name = "leased_by") private String leasedBy;
    @Column(name = "lease_token") private UUID leaseToken;
    @Column(name = "lease_expires_at") private Instant leaseExpiresAt;
    @Column(name = "started_at") private Instant startedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected StepRun() {}

    public static StepRun queue(UUID runId, UUID definitionId, String stepKey,
            int maxAttempts, JsonNode input, Instant now) {
        StepRun step = new StepRun();
        step.id = UUID.randomUUID();
        step.workflowRunId = runId;
        step.stepDefinitionId = definitionId;
        step.stepKey = stepKey;
        step.status = StepRunStatus.QUEUED;
        step.attemptCount = 0;
        step.maxAttempts = maxAttempts;
        step.inputJson = input;
        // Immediate work is made slightly overdue so small app/database clock skew cannot
        // cause a freshly delivered queue message to be acknowledged before it is leaseable.
        step.availableAt = now.minusSeconds(1);
        step.createdAt = now;
        step.updatedAt = now;
        return step;
    }

    public static StepRun schedule(UUID runId, UUID definitionId, String stepKey,
            int maxAttempts, JsonNode input, Instant dueAt, Instant now) {
        StepRun step = queue(runId, definitionId, stepKey, maxAttempts, input, now);
        step.status = StepRunStatus.RETRY_SCHEDULED;
        step.availableAt = dueAt;
        step.nextRetryAt = dueAt;
        return step;
    }

    public UUID getId() { return id; }
    public UUID getWorkflowRunId() { return workflowRunId; }
    public UUID getStepDefinitionId() { return stepDefinitionId; }
    public String getStepKey() { return stepKey; }
    public StepRunStatus getStatus() { return status; }
    public int getAttemptCount() { return attemptCount; }
    public int getMaxAttempts() { return maxAttempts; }
    public JsonNode getInputJson() { return inputJson; }
    public JsonNode getOutputJson() { return outputJson; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getNextRetryAt() { return nextRetryAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public UUID getLeaseToken() { return leaseToken; }

    public boolean canComplete(UUID token) {
        return status == StepRunStatus.RUNNING && leaseToken != null && leaseToken.equals(token);
    }

    public void markSucceeded(JsonNode output, Instant now) {
        status = StepRunStatus.SUCCEEDED;
        outputJson = output;
        errorMessage = null;
        completedAt = now;
        updatedAt = now;
        clearLease();
    }

    public void markFailed(String error, Instant now) {
        status = StepRunStatus.FAILED;
        errorMessage = error;
        completedAt = now;
        updatedAt = now;
        clearLease();
    }

    public void markRetryScheduled(String error, Instant retryAt, Instant now) {
        status = StepRunStatus.RETRY_SCHEDULED;
        errorMessage = error;
        nextRetryAt = retryAt;
        updatedAt = now;
        clearLease();
    }

    public void markQueued(Instant now) {
        status = StepRunStatus.QUEUED;
        availableAt = now.minusSeconds(1);
        nextRetryAt = null;
        updatedAt = now;
        clearLease();
    }

    public void markRecovered(Instant now) { markQueued(now); }

    public void markWaitingForApproval(Instant now) {
        status = StepRunStatus.WAITING_FOR_APPROVAL;
        updatedAt = now;
        clearLease();
    }

    public void markDeadLettered(String error, Instant now) {
        status = StepRunStatus.DEAD_LETTERED;
        errorMessage = error;
        completedAt = now;
        updatedAt = now;
        clearLease();
    }

    public void cancel(Instant now) {
        status = StepRunStatus.CANCELLED;
        completedAt = now;
        updatedAt = now;
        clearLease();
    }

    private void clearLease() {
        leasedBy = null;
        leaseToken = null;
        leaseExpiresAt = null;
    }
}
