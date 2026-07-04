package com.taskforge.workflows.service;

import com.taskforge.common.exception.NotFoundException;
import com.taskforge.workflows.api.dto.PageResponse;
import com.taskforge.workflows.api.dto.StepRunResponse;
import com.taskforge.workflows.api.dto.WorkflowEventResponse;
import com.taskforge.workflows.api.dto.WorkflowRunResponse;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowEventRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowQueryService {
    private final WorkflowRunRepository runRepository;
    private final StepRunRepository stepRepository;
    private final WorkflowEventRepository eventRepository;

    public WorkflowQueryService(WorkflowRunRepository runRepository, StepRunRepository stepRepository,
            WorkflowEventRepository eventRepository) {
        this.runRepository = runRepository;
        this.stepRepository = stepRepository;
        this.eventRepository = eventRepository;
    }

    @Transactional(readOnly = true)
    public WorkflowRunResponse get(UUID runId) {
        WorkflowRun run = requireRun(runId);
        List<StepRunResponse> steps = stepRepository.findAllByWorkflowRunIdOrderByCreatedAtAsc(runId)
                .stream().map(StepRunResponse::from).toList();
        return WorkflowRunResponse.from(run, steps);
    }

    @Transactional(readOnly = true)
    public List<WorkflowEventResponse> events(UUID runId) {
        requireRun(runId);
        return eventRepository.findAllByWorkflowRunIdOrderBySequenceNumberAsc(runId)
                .stream().map(WorkflowEventResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<WorkflowRunResponse> list(UUID projectId, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new com.taskforge.common.exception.ValidationException(
                    "page must be non-negative and size must be between 1 and 100");
        }
        var pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        return PageResponse.from(runRepository.findAllByProjectId(projectId, pageable)
                .map(run -> WorkflowRunResponse.from(run, List.of())));
    }

    @Transactional(readOnly = true)
    public WorkflowRun requireRun(UUID runId) {
        return runRepository.findById(runId).orElseThrow(() -> new NotFoundException("Workflow run not found"));
    }
}
