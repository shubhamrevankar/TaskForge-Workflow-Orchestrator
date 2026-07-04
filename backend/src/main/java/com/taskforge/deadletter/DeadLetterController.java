package com.taskforge.deadletter;

import com.taskforge.security.ProjectAuthorizationService;
import com.taskforge.workflows.domain.StepRun;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class DeadLetterController {
    private final DeadLetterService service;
    private final DeadLetterReplayService replayService;
    private final ProjectAuthorizationService authorization;

    public DeadLetterController(DeadLetterService service, DeadLetterReplayService replayService,
            ProjectAuthorizationService authorization) {
        this.service = service;
        this.replayService = replayService;
        this.authorization = authorization;
    }

    @GetMapping("/projects/{projectId}/dead-letter-steps")
    public List<DeadLetterResponse> list(@PathVariable UUID projectId, Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        return service.list(projectId).stream().map(DeadLetterResponse::from).toList();
    }

    @GetMapping("/dead-letter-steps/{deadLetterId}")
    public DeadLetterResponse get(@PathVariable UUID deadLetterId, Authentication authentication) {
        DeadLetterStep dead = service.get(deadLetterId);
        authorization.requireProject(authentication, dead.getProjectId());
        return DeadLetterResponse.from(dead);
    }

    @PostMapping("/dead-letter-steps/{deadLetterId}/replay")
    public ReplayResponse replay(@PathVariable UUID deadLetterId, Authentication authentication) {
        DeadLetterStep dead = service.get(deadLetterId);
        authorization.requireProject(authentication, dead.getProjectId());
        StepRun replay = replayService.replay(deadLetterId);
        return new ReplayResponse("REQUEUED", replay.getId());
    }

    public record DeadLetterResponse(UUID id, UUID workflowRunId, UUID stepRunId,
            String reason, String lastError, boolean replayed, UUID replayStepRunId,
            Instant createdAt, Instant replayedAt) {
        static DeadLetterResponse from(DeadLetterStep dead) {
            return new DeadLetterResponse(dead.getId(), dead.getWorkflowRunId(), dead.getStepRunId(),
                    dead.getReason(), dead.getLastError(), dead.isReplayed(), dead.getReplayStepRunId(),
                    dead.getCreatedAt(), dead.getReplayedAt());
        }
    }

    public record ReplayResponse(String status, UUID stepRunId) {}
}
