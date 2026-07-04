package com.taskforge.workflows.domain;

import com.taskforge.workflows.domain.enums.WorkflowRunStatus;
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
@Table(name = "workflow_runs")
public class WorkflowRun {
    @Id private UUID id;
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(name = "workflow_definition_id", nullable = false) private UUID workflowDefinitionId;
    @Column(name = "workflow_version_id", nullable = false) private UUID workflowVersionId;
    @Column(name = "idempotency_key") private String idempotencyKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private WorkflowRunStatus status;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "input_json", nullable = false, columnDefinition = "jsonb")
    private JsonNode inputJson;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "output_json", columnDefinition = "jsonb")
    private JsonNode outputJson;
    @Column(name = "started_at") private Instant startedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected WorkflowRun() {}

    public static WorkflowRun start(UUID projectId, UUID definitionId, UUID versionId,
            String idempotencyKey, JsonNode input, Instant now) {
        WorkflowRun run = new WorkflowRun();
        run.id = UUID.randomUUID();
        run.projectId = projectId;
        run.workflowDefinitionId = definitionId;
        run.workflowVersionId = versionId;
        run.idempotencyKey = idempotencyKey;
        run.status = WorkflowRunStatus.RUNNING;
        run.inputJson = input;
        run.startedAt = now;
        run.createdAt = now;
        run.updatedAt = now;
        return run;
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getWorkflowDefinitionId() { return workflowDefinitionId; }
    public UUID getWorkflowVersionId() { return workflowVersionId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public WorkflowRunStatus getStatus() { return status; }
    public JsonNode getInputJson() { return inputJson; }
    public JsonNode getOutputJson() { return outputJson; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void markSucceeded(JsonNode output, Instant now) {
        status = WorkflowRunStatus.SUCCEEDED;
        outputJson = output;
        completedAt = now;
        updatedAt = now;
    }

    public void markFailed(Instant now) {
        status = WorkflowRunStatus.FAILED;
        completedAt = now;
        updatedAt = now;
    }

    public void cancel(Instant now) {
        status = WorkflowRunStatus.CANCELLED;
        completedAt = now;
        updatedAt = now;
    }

    public void resume(Instant now) {
        status = WorkflowRunStatus.RUNNING;
        completedAt = null;
        updatedAt = now;
    }

    public void markWaiting(Instant now) {
        status = WorkflowRunStatus.WAITING;
        updatedAt = now;
    }
}
