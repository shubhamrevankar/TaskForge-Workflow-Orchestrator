package com.taskforge.workflows.domain;

import tools.jackson.databind.JsonNode;
import com.taskforge.workflows.domain.enums.WorkflowVersionStatus;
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

@Entity
@Table(name = "workflow_versions")
public class WorkflowVersion {
    @Id private UUID id;
    @Column(name = "workflow_definition_id", nullable = false) private UUID workflowDefinitionId;
    @Column(nullable = false) private int version;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private WorkflowVersionStatus status;
    @Column(name = "start_step_key", nullable = false) private String startStepKey;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "definition_json", nullable = false, columnDefinition = "jsonb")
    private JsonNode definitionJson;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected WorkflowVersion() {}

    public WorkflowVersion(UUID definitionId, String startStepKey, JsonNode definitionJson, Instant now) {
        this.id = UUID.randomUUID();
        this.workflowDefinitionId = definitionId;
        this.version = 1;
        this.status = WorkflowVersionStatus.ACTIVE;
        this.startStepKey = startStepKey;
        this.definitionJson = definitionJson;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getWorkflowDefinitionId() { return workflowDefinitionId; }
    public int getVersion() { return version; }
    public WorkflowVersionStatus getStatus() { return status; }
    public String getStartStepKey() { return startStepKey; }
    public JsonNode getDefinitionJson() { return definitionJson; }
}
