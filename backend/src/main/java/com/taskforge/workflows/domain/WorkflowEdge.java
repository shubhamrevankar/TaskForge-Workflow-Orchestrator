package com.taskforge.workflows.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workflow_edges")
public class WorkflowEdge {
    @Id private UUID id;
    @Column(name = "workflow_version_id", nullable = false) private UUID workflowVersionId;
    @Column(name = "source_step_key", nullable = false) private String sourceStepKey;
    @Column(name = "target_step_key", nullable = false) private String targetStepKey;
    @Column(name = "condition_type", nullable = false) private String conditionType;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected WorkflowEdge() {}

    public WorkflowEdge(UUID versionId, String source, String target, Instant now) {
        id = UUID.randomUUID(); workflowVersionId = versionId; sourceStepKey = source;
        targetStepKey = target; conditionType = "ALL_SUCCESS"; createdAt = now;
    }

    public String getSourceStepKey() { return sourceStepKey; }
    public String getTargetStepKey() { return targetStepKey; }
}
