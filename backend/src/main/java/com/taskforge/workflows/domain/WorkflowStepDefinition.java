package com.taskforge.workflows.domain;

import tools.jackson.databind.JsonNode;
import com.taskforge.workflows.domain.enums.StepType;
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
@Table(name = "workflow_step_definitions")
public class WorkflowStepDefinition {
    @Id private UUID id;
    @Column(name = "workflow_version_id", nullable = false) private UUID workflowVersionId;
    @Column(name = "step_key", nullable = false) private String stepKey;
    @Column(nullable = false) private String name;
    @Enumerated(EnumType.STRING) @Column(name = "step_type", nullable = false) private StepType stepType;
    @Column(name = "next_step_key") private String nextStepKey;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "config_json", nullable = false, columnDefinition = "jsonb")
    private JsonNode configJson;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "retry_policy_json", nullable = false, columnDefinition = "jsonb")
    private JsonNode retryPolicyJson;
    @Column(name = "timeout_seconds", nullable = false) private int timeoutSeconds;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected WorkflowStepDefinition() {}

    public WorkflowStepDefinition(UUID versionId, String stepKey, String name, StepType stepType,
            String nextStepKey, JsonNode config, JsonNode retryPolicy, int timeoutSeconds, Instant now) {
        this.id = UUID.randomUUID();
        this.workflowVersionId = versionId;
        this.stepKey = stepKey;
        this.name = name;
        this.stepType = stepType;
        this.nextStepKey = nextStepKey;
        this.configJson = config;
        this.retryPolicyJson = retryPolicy;
        this.timeoutSeconds = timeoutSeconds;
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getWorkflowVersionId() { return workflowVersionId; }
    public String getStepKey() { return stepKey; }
    public String getName() { return name; }
    public StepType getStepType() { return stepType; }
    public String getNextStepKey() { return nextStepKey; }
    public JsonNode getConfigJson() { return configJson; }
    public JsonNode getRetryPolicyJson() { return retryPolicyJson; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
}
