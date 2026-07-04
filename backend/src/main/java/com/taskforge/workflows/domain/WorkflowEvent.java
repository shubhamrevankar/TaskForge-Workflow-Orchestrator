package com.taskforge.workflows.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;

@Entity
@Table(name = "workflow_events")
public class WorkflowEvent {
    @Id private UUID id;
    @Column(name = "workflow_run_id", nullable = false) private UUID workflowRunId;
    @Column(name = "step_run_id") private UUID stepRunId;
    @Column(name = "sequence_number", insertable = false, updatable = false) private long sequenceNumber;
    @Column(name = "event_type", nullable = false) private String eventType;
    @Column(nullable = false) private String message;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "metadata_json", columnDefinition = "jsonb") private JsonNode metadataJson;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected WorkflowEvent() {}

    public static WorkflowEvent create(UUID runId, UUID stepRunId, String type,
            String message, JsonNode metadata, Instant now) {
        WorkflowEvent event = new WorkflowEvent();
        event.id = UUID.randomUUID();
        event.workflowRunId = runId;
        event.stepRunId = stepRunId;
        event.eventType = type;
        event.message = message;
        event.metadataJson = metadata;
        event.createdAt = now;
        return event;
    }

    public UUID getId() { return id; }
    public UUID getWorkflowRunId() { return workflowRunId; }
    public UUID getStepRunId() { return stepRunId; }
    public long getSequenceNumber() { return sequenceNumber; }
    public String getEventType() { return eventType; }
    public String getMessage() { return message; }
    public JsonNode getMetadataJson() { return metadataJson; }
    public Instant getCreatedAt() { return createdAt; }
}
