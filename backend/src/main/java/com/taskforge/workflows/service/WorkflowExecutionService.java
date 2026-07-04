package com.taskforge.workflows.service;

import com.taskforge.common.exception.ValidationException;
import com.taskforge.workflows.domain.WorkflowDefinition;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.repository.WorkflowDefinitionRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class WorkflowExecutionService {
    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("^[A-Za-z0-9._:-]{1,200}$");
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowRunRepository runRepository;
    private final WorkflowTriggerTransaction triggerTransaction;

    public WorkflowExecutionService(WorkflowDefinitionRepository definitionRepository,
            WorkflowRunRepository runRepository, WorkflowTriggerTransaction triggerTransaction) {
        this.definitionRepository = definitionRepository;
        this.runRepository = runRepository;
        this.triggerTransaction = triggerTransaction;
    }

    public WorkflowRun trigger(UUID projectId, String workflowKey, String idempotencyKey, JsonNode input) {
        String normalizedKey = normalize(idempotencyKey);
        WorkflowDefinition definition = definitionRepository.findByProjectIdAndKey(projectId, workflowKey)
                .orElseThrow(() -> new com.taskforge.common.exception.NotFoundException("Workflow not found"));
        if (normalizedKey != null) {
            Optional<WorkflowRun> existing = runRepository
                    .findByProjectIdAndWorkflowDefinitionIdAndIdempotencyKey(projectId, definition.getId(), normalizedKey);
            if (existing.isPresent()) return existing.get();
        }
        try {
            return triggerTransaction.create(projectId, workflowKey, normalizedKey, input);
        } catch (DataIntegrityViolationException exception) {
            if (normalizedKey == null) throw exception;
            return runRepository.findByProjectIdAndWorkflowDefinitionIdAndIdempotencyKey(
                            projectId, definition.getId(), normalizedKey)
                    .orElseThrow(() -> exception);
        }
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        if (!IDEMPOTENCY_KEY.matcher(value).matches()) {
            throw new ValidationException("Idempotency-Key must be 1-200 safe ASCII characters");
        }
        return value;
    }
}
