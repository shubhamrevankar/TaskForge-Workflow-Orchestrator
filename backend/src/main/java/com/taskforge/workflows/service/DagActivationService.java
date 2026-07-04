package com.taskforge.workflows.service;

import com.taskforge.outbox.OutboxService;
import com.taskforge.queue.TaskMessage;
import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.WorkflowEvent;
import com.taskforge.workflows.domain.WorkflowStepDefinition;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import com.taskforge.workflows.repository.StepDefinitionRepository;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEdgeRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.sql.Timestamp;

@Service
public class DagActivationService {
    private final WorkflowEdgeRepository edges;
    private final StepDefinitionRepository definitions;
    private final StepRunRepository runs;
    private final WorkflowEventRepository events;
    private final OutboxService outbox;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public DagActivationService(WorkflowEdgeRepository edges, StepDefinitionRepository definitions,
            StepRunRepository runs, WorkflowEventRepository events, OutboxService outbox,
            JdbcTemplate jdbc, ObjectMapper mapper) {
        this.edges = edges; this.definitions = definitions; this.runs = runs; this.events = events;
        this.outbox = outbox; this.jdbc = jdbc; this.mapper = mapper;
    }

    public ActivationResult activate(UUID runId, UUID versionId, String completedKey,
            JsonNode completedOutput, Instant now) {
        var outgoing = edges.findAllByWorkflowVersionIdAndSourceStepKey(versionId, completedKey);
        int activated = 0;
        for (var edge : outgoing) {
            String target = edge.getTargetStepKey();
            boolean ready = edges.findAllByWorkflowVersionIdAndTargetStepKey(versionId, target).stream()
                    .allMatch(predecessor -> runs.findAllByWorkflowRunIdAndStepKey(runId,
                            predecessor.getSourceStepKey()).stream()
                            .anyMatch(step -> step.getStatus() == StepRunStatus.SUCCEEDED));
            if (!ready) continue;
            WorkflowStepDefinition definition = definitions.findByWorkflowVersionIdAndStepKey(versionId, target)
                    .orElseThrow();
            JsonNode input = mergedInput(runId, versionId, target, completedOutput);
            UUID id = insertOnce(runId, definition, input, now);
            if (id == null) continue;
            activated++;
            events.save(WorkflowEvent.create(runId, id, "STEP_QUEUED",
                    "DAG step " + target + " became ready", null, now));
            outbox.enqueueStep(new TaskMessage(id, runId));
        }
        long expected = definitions.findAllByWorkflowVersionIdOrderByCreatedAtAsc(versionId).size();
        long succeeded = runs.findAllByWorkflowRunIdOrderByCreatedAtAsc(runId).stream()
                .filter(step -> step.getStatus() == StepRunStatus.SUCCEEDED).count();
        return new ActivationResult(activated, activated == 0 && succeeded == expected);
    }

    private JsonNode mergedInput(UUID runId, UUID versionId, String target, JsonNode fallback) {
        var predecessors = edges.findAllByWorkflowVersionIdAndTargetStepKey(versionId, target);
        if (predecessors.size() == 1) return fallback;
        var merged = mapper.createObjectNode();
        predecessors.stream().sorted((a, b) -> a.getSourceStepKey().compareTo(b.getSourceStepKey()))
                .forEach(edge -> runs.findAllByWorkflowRunIdAndStepKey(runId, edge.getSourceStepKey()).stream()
                        .filter(step -> step.getStatus() == StepRunStatus.SUCCEEDED).findFirst()
                        .ifPresent(step -> merged.set(edge.getSourceStepKey(), step.getOutputJson())));
        return merged;
    }

    private UUID insertOnce(UUID runId, WorkflowStepDefinition definition, JsonNode input, Instant now) {
        UUID id = UUID.randomUUID();
        int maxAttempts = definition.getRetryPolicyJson().get("maxAttempts").intValue();
        List<UUID> inserted = jdbc.query("""
                    INSERT INTO step_runs(id, workflow_run_id, step_definition_id, step_key, status,
                        attempt_count, max_attempts, input_json, available_at, created_at, updated_at)
                    VALUES (?, ?, ?, ?, 'QUEUED', 0, ?, ?::jsonb, ?, ?, ?)
                    ON CONFLICT (workflow_run_id, step_definition_id)
                        WHERE status IN ('PENDING','QUEUED','RUNNING','RETRY_SCHEDULED','WAITING_FOR_APPROVAL','SUCCEEDED')
                    DO NOTHING RETURNING id
                    """, (result, row) -> result.getObject(1, UUID.class), id, runId, definition.getId(),
                    definition.getStepKey(), maxAttempts, input.toString(), Timestamp.from(now.minusSeconds(1)),
                    Timestamp.from(now), Timestamp.from(now));
        return inserted.isEmpty() ? null : inserted.getFirst();
    }

    public record ActivationResult(int activated, boolean workflowComplete) {}
}
