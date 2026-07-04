package com.taskforge.queue;

import java.util.UUID;

public record TaskMessage(UUID stepRunId, UUID workflowRunId, int version) {
    public TaskMessage(UUID stepRunId, UUID workflowRunId) { this(stepRunId, workflowRunId, 1); }
}
