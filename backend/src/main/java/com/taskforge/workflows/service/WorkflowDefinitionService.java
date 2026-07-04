package com.taskforge.workflows.service;

import tools.jackson.databind.ObjectMapper;
import com.taskforge.common.exception.ConflictException;
import com.taskforge.common.exception.NotFoundException;
import com.taskforge.projects.repository.ProjectRepository;
import com.taskforge.workflows.api.dto.CreateStepRequest;
import com.taskforge.workflows.api.dto.CreateWorkflowRequest;
import com.taskforge.workflows.api.dto.WorkflowResponse;
import com.taskforge.workflows.domain.WorkflowDefinition;
import com.taskforge.workflows.domain.WorkflowEdge;
import com.taskforge.workflows.domain.WorkflowStepDefinition;
import com.taskforge.workflows.domain.WorkflowVersion;
import com.taskforge.workflows.domain.enums.WorkflowVersionStatus;
import com.taskforge.workflows.repository.StepDefinitionRepository;
import com.taskforge.workflows.repository.WorkflowDefinitionRepository;
import com.taskforge.workflows.repository.WorkflowEdgeRepository;
import com.taskforge.workflows.repository.WorkflowVersionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowDefinitionService {
    private final ProjectRepository projectRepository;
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowVersionRepository versionRepository;
    private final StepDefinitionRepository stepRepository;
    private final WorkflowDefinitionValidator validator;
    private final WorkflowEdgeRepository edgeRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public WorkflowDefinitionService(ProjectRepository projectRepository,
            WorkflowDefinitionRepository definitionRepository, WorkflowVersionRepository versionRepository,
            StepDefinitionRepository stepRepository, WorkflowDefinitionValidator validator,
            WorkflowEdgeRepository edgeRepository,
            ObjectMapper objectMapper, Clock clock) {
        this.projectRepository = projectRepository;
        this.definitionRepository = definitionRepository;
        this.versionRepository = versionRepository;
        this.stepRepository = stepRepository;
        this.validator = validator;
        this.edgeRepository = edgeRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public WorkflowResponse create(UUID projectId, CreateWorkflowRequest request) {
        if (!projectRepository.existsById(projectId)) throw new NotFoundException("Project not found");
        validator.validate(request);
        Instant now = Instant.now(clock);
        try {
            WorkflowDefinition definition = definitionRepository.saveAndFlush(WorkflowDefinition.create(
                    projectId, request.key(), request.name().trim(), request.description(), now));
            WorkflowVersion version = versionRepository.saveAndFlush(new WorkflowVersion(
                    definition.getId(), request.startStep(), objectMapper.valueToTree(request), now));
            for (CreateStepRequest step : request.steps()) {
                stepRepository.save(new WorkflowStepDefinition(version.getId(), step.key(), step.name().trim(),
                        step.type(), step.nextStep(), step.config(), objectMapper.valueToTree(step.retryPolicy()),
                        step.timeoutSeconds(), now));
            }
            stepRepository.flush();
            if (request.edges() != null && !request.edges().isEmpty()) {
                request.edges().forEach(edge -> edgeRepository.save(
                        new WorkflowEdge(version.getId(), edge.source(), edge.target(), now)));
            } else {
                request.steps().stream().filter(step -> step.nextStep() != null).forEach(step ->
                        edgeRepository.save(new WorkflowEdge(version.getId(), step.key(), step.nextStep(), now)));
            }
            edgeRepository.flush();
            return WorkflowResponse.from(definition, version);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("Workflow key already exists in this project");
        }
    }

    @Transactional(readOnly = true)
    public WorkflowResponse get(UUID projectId, String key) {
        WorkflowDefinition definition = definitionRepository.findByProjectIdAndKey(projectId, key)
                .orElseThrow(() -> new NotFoundException("Workflow not found"));
        WorkflowVersion version = activeVersion(definition.getId());
        return WorkflowResponse.from(definition, version);
    }

    @Transactional(readOnly = true)
    public List<WorkflowResponse> list(UUID projectId) {
        return definitionRepository.findAllByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(definition -> WorkflowResponse.from(definition, activeVersion(definition.getId())))
                .toList();
    }

    private WorkflowVersion activeVersion(UUID definitionId) {
        return versionRepository.findByWorkflowDefinitionIdAndStatus(definitionId, WorkflowVersionStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Active workflow version not found"));
    }
}
