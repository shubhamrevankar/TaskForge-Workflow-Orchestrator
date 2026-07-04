package com.taskforge.deadletter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dead_letter_steps")
public class DeadLetterStep {
    @Id private UUID id;
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(name = "workflow_run_id", nullable = false) private UUID workflowRunId;
    @Column(name = "step_run_id", nullable = false) private UUID stepRunId;
    @Column(nullable = false) private String reason;
    @Column(name = "last_error") private String lastError;
    @Column(nullable = false) private boolean replayed;
    @Column(name = "replay_step_run_id") private UUID replayStepRunId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "replayed_at") private Instant replayedAt;

    protected DeadLetterStep() {}

    public static DeadLetterStep create(UUID projectId, UUID runId, UUID stepRunId,
            String reason, String error, Instant now) {
        DeadLetterStep dead = new DeadLetterStep();
        dead.id = UUID.randomUUID();
        dead.projectId = projectId;
        dead.workflowRunId = runId;
        dead.stepRunId = stepRunId;
        dead.reason = reason;
        dead.lastError = error;
        dead.createdAt = now;
        return dead;
    }

    public void markReplayed(UUID replayStepRunId, Instant now) {
        this.replayed = true;
        this.replayStepRunId = replayStepRunId;
        this.replayedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getWorkflowRunId() { return workflowRunId; }
    public UUID getStepRunId() { return stepRunId; }
    public String getReason() { return reason; }
    public String getLastError() { return lastError; }
    public boolean isReplayed() { return replayed; }
    public UUID getReplayStepRunId() { return replayStepRunId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReplayedAt() { return replayedAt; }
}
