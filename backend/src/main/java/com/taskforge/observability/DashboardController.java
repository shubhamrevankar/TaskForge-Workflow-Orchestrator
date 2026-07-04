package com.taskforge.observability;

import com.taskforge.security.ProjectAuthorizationService;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/dashboard/metrics")
public class DashboardController {
    private final JdbcTemplate jdbcTemplate;
    private final ProjectAuthorizationService authorization;

    public DashboardController(JdbcTemplate jdbcTemplate, ProjectAuthorizationService authorization) {
        this.jdbcTemplate = jdbcTemplate;
        this.authorization = authorization;
    }

    @GetMapping
    public DashboardMetrics metrics(@PathVariable UUID projectId, Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        long active = count("SELECT count(*) FROM workflow_runs WHERE project_id = ? AND status IN ('RUNNING','WAITING')", projectId);
        long succeeded = count("SELECT count(*) FROM workflow_runs WHERE project_id = ? AND status = 'SUCCEEDED'", projectId);
        long failed = count("SELECT count(*) FROM workflow_runs WHERE project_id = ? AND status = 'FAILED'", projectId);
        long retries = count("SELECT count(*) FROM workflow_events e JOIN workflow_runs r ON r.id=e.workflow_run_id "
                + "WHERE r.project_id = ? AND e.event_type = 'STEP_RETRY_SCHEDULED'", projectId);
        long deadLetters = count("SELECT count(*) FROM dead_letter_steps WHERE project_id = ? AND replayed = false", projectId);
        Double average = jdbcTemplate.queryForObject("SELECT COALESCE(avg(extract(epoch FROM (completed_at-started_at))),0) "
                + "FROM workflow_runs WHERE project_id = ? AND completed_at IS NOT NULL", Double.class, projectId);
        long workers = count("SELECT count(*) FROM workers WHERE status = 'ACTIVE'");
        long staleWorkers = count("SELECT count(*) FROM workers WHERE status = 'ACTIVE' "
                + "AND last_heartbeat_at < now() - interval '30 seconds'");
        long pendingOutbox = count("SELECT count(*) FROM outbox_messages WHERE status <> 'PUBLISHED'");
        return new DashboardMetrics(active, succeeded, failed, retries, deadLetters,
                average == null ? 0 : average, workers, staleWorkers, pendingOutbox);
    }

    private long count(String sql, Object... arguments) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, arguments);
        return value == null ? 0 : value;
    }

    public record DashboardMetrics(long activeWorkflows, long successfulWorkflows, long failedWorkflows,
            long retryCount, long deadLetterCount, double averageRunDurationSeconds,
            long activeWorkers, long staleWorkers, long pendingOutboxMessages) {}
}
