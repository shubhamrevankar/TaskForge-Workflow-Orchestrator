package com.taskforge.workflows.api;

import com.taskforge.security.ProjectAuthorizationService;
import com.taskforge.workflows.api.dto.CreateWorkflowRequest;
import com.taskforge.workflows.api.dto.WorkflowResponse;
import com.taskforge.workflows.service.WorkflowDefinitionService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/workflows")
public class WorkflowDefinitionController {
    private final WorkflowDefinitionService service;
    private final ProjectAuthorizationService authorization;

    public WorkflowDefinitionController(WorkflowDefinitionService service, ProjectAuthorizationService authorization) {
        this.service = service;
        this.authorization = authorization;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorkflowResponse create(@PathVariable UUID projectId, Authentication authentication,
            @Valid @RequestBody CreateWorkflowRequest request) {
        authorization.requireProject(authentication, projectId);
        return service.create(projectId, request);
    }

    @GetMapping
    public List<WorkflowResponse> list(@PathVariable UUID projectId, Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        return service.list(projectId);
    }

    @GetMapping("/{workflowKey}")
    public WorkflowResponse get(@PathVariable UUID projectId, @PathVariable String workflowKey,
            Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        return service.get(projectId, workflowKey);
    }
}
