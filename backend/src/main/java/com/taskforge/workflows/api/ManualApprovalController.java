package com.taskforge.workflows.api;

import com.taskforge.security.ProjectAuthorizationService;
import com.taskforge.security.ProjectPrincipal;
import com.taskforge.workflows.api.dto.StepRunResponse;
import com.taskforge.workflows.service.ManualApprovalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/step-runs/{stepRunId}")
public class ManualApprovalController {
    private final ManualApprovalService service;
    private final ProjectAuthorizationService authorization;

    public ManualApprovalController(ManualApprovalService service, ProjectAuthorizationService authorization) {
        this.service = service;
        this.authorization = authorization;
    }

    @PostMapping("/approve")
    public StepRunResponse approve(@PathVariable UUID stepRunId, Authentication authentication,
            @Valid @RequestBody(required = false) DecisionRequest request) {
        UUID projectId = service.projectId(stepRunId);
        authorization.requireProject(authentication, projectId);
        ProjectPrincipal principal = (ProjectPrincipal) authentication.getPrincipal();
        return StepRunResponse.from(service.decide(stepRunId, principal.apiKeyId(),
                request == null ? null : request.comment(), true));
    }

    @PostMapping("/reject")
    public StepRunResponse reject(@PathVariable UUID stepRunId, Authentication authentication,
            @Valid @RequestBody(required = false) DecisionRequest request) {
        UUID projectId = service.projectId(stepRunId);
        authorization.requireProject(authentication, projectId);
        ProjectPrincipal principal = (ProjectPrincipal) authentication.getPrincipal();
        return StepRunResponse.from(service.decide(stepRunId, principal.apiKeyId(),
                request == null ? null : request.comment(), false));
    }

    public record DecisionRequest(@Size(max = 1000) String comment) {}
}
