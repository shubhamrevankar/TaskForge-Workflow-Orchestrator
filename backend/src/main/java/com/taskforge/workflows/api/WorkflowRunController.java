package com.taskforge.workflows.api;

import com.taskforge.security.ProjectAuthorizationService;
import com.taskforge.workflows.api.dto.PageResponse;
import com.taskforge.workflows.api.dto.WorkflowEventResponse;
import com.taskforge.workflows.api.dto.WorkflowRunResponse;
import com.taskforge.workflows.domain.WorkflowRun;
import com.taskforge.workflows.service.WorkflowExecutionService;
import com.taskforge.workflows.service.WorkflowCancellationService;
import com.taskforge.workflows.service.WorkflowQueryService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1")
public class WorkflowRunController {
    private final WorkflowExecutionService executionService;
    private final WorkflowQueryService queryService;
    private final ProjectAuthorizationService authorization;
    private final WorkflowCancellationService cancellationService;

    public WorkflowRunController(WorkflowExecutionService executionService,
            WorkflowQueryService queryService, ProjectAuthorizationService authorization,
            WorkflowCancellationService cancellationService) {
        this.executionService = executionService;
        this.queryService = queryService;
        this.authorization = authorization;
        this.cancellationService = cancellationService;
    }

    @PostMapping("/projects/{projectId}/workflows/{workflowKey}/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkflowRunResponse trigger(@PathVariable UUID projectId, @PathVariable String workflowKey,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody JsonNode input, Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        WorkflowRun run = executionService.trigger(projectId, workflowKey, idempotencyKey, input);
        return queryService.get(run.getId());
    }

    @GetMapping("/projects/{projectId}/workflow-runs")
    public PageResponse<WorkflowRunResponse> list(@PathVariable UUID projectId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        return queryService.list(projectId, page, size);
    }

    @GetMapping("/workflow-runs/{runId}")
    public WorkflowRunResponse get(@PathVariable UUID runId, Authentication authentication) {
        WorkflowRun run = queryService.requireRun(runId);
        authorization.requireProject(authentication, run.getProjectId());
        return queryService.get(runId);
    }

    @GetMapping("/workflow-runs/{runId}/events")
    public List<WorkflowEventResponse> events(@PathVariable UUID runId, Authentication authentication) {
        WorkflowRun run = queryService.requireRun(runId);
        authorization.requireProject(authentication, run.getProjectId());
        return queryService.events(runId);
    }

    @PostMapping("/workflow-runs/{runId}/cancel")
    public WorkflowRunResponse cancel(@PathVariable UUID runId, Authentication authentication) {
        WorkflowRun run = queryService.requireRun(runId);
        authorization.requireProject(authentication, run.getProjectId());
        cancellationService.cancel(runId);
        return queryService.get(runId);
    }
}
