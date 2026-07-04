package com.taskforge.workflows.api.dto;

import com.taskforge.workflows.domain.WorkflowRun;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record WorkflowRunResponse(UUID id, UUID projectId, UUID workflowDefinitionId,
        UUID workflowVersionId, String idempotencyKey, String status, JsonNode input,
        JsonNode output, Instant startedAt, Instant completedAt, Instant createdAt,
        List<StepRunResponse> steps) {
    public static WorkflowRunResponse from(WorkflowRun run, List<StepRunResponse> steps) {
        return new WorkflowRunResponse(run.getId(), run.getProjectId(), run.getWorkflowDefinitionId(),
                run.getWorkflowVersionId(), run.getIdempotencyKey(), run.getStatus().name(),
                run.getInputJson(), run.getOutputJson(), run.getStartedAt(), run.getCompletedAt(),
                run.getCreatedAt(), steps);
    }
}
