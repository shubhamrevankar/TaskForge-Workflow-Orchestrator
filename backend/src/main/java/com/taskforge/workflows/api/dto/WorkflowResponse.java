package com.taskforge.workflows.api.dto;

import tools.jackson.databind.JsonNode;
import com.taskforge.workflows.domain.WorkflowDefinition;
import com.taskforge.workflows.domain.WorkflowVersion;
import java.time.Instant;
import java.util.UUID;

public record WorkflowResponse(UUID id, UUID projectId, String key, String name, String description,
        int version, String status, JsonNode definition, Instant createdAt) {
    public static WorkflowResponse from(WorkflowDefinition definition, WorkflowVersion version) {
        return new WorkflowResponse(definition.getId(), definition.getProjectId(), definition.getKey(),
                definition.getName(), definition.getDescription(), version.getVersion(),
                version.getStatus().name(), version.getDefinitionJson(), definition.getCreatedAt());
    }
}
