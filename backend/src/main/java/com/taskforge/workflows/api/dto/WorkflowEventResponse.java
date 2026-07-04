package com.taskforge.workflows.api.dto;

import com.taskforge.workflows.domain.WorkflowEvent;
import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record WorkflowEventResponse(UUID id, UUID stepRunId, long sequenceNumber,
        String eventType, String message, JsonNode metadata, Instant createdAt) {
    public static WorkflowEventResponse from(WorkflowEvent event) {
        return new WorkflowEventResponse(event.getId(), event.getStepRunId(), event.getSequenceNumber(),
                event.getEventType(), event.getMessage(), event.getMetadataJson(), event.getCreatedAt());
    }
}
