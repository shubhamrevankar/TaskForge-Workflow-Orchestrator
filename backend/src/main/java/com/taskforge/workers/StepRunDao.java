package com.taskforge.workers;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class StepRunDao {
    private final JdbcTemplate jdbcTemplate;

    public StepRunDao(JdbcTemplate jdbcTemplate) { this.jdbcTemplate = jdbcTemplate; }

    public Optional<Lease> tryLeaseNext(String workerName, Duration duration) {
        UUID leaseToken = UUID.randomUUID();
        String sql = """
                UPDATE step_runs sr
                SET status = 'RUNNING',
                    attempt_count = attempt_count + 1,
                    leased_by = ?,
                    lease_token = ?,
                    lease_expires_at = now() + make_interval(secs => ?),
                    started_at = COALESCE(started_at, now()),
                    updated_at = now()
                WHERE sr.id = (
                    SELECT candidate.id
                    FROM step_runs candidate
                    JOIN workflow_runs wr ON wr.id = candidate.workflow_run_id
                    WHERE candidate.status = 'QUEUED'
                      AND candidate.available_at <= now()
                      AND wr.status = 'RUNNING'
                    ORDER BY candidate.available_at, candidate.created_at, candidate.id
                    FOR UPDATE OF candidate SKIP LOCKED
                    LIMIT 1
                )
                RETURNING sr.id, sr.lease_token
                """;
        return jdbcTemplate.query(sql, resultSet -> resultSet.next()
                        ? Optional.of(new Lease(resultSet.getObject("id", UUID.class),
                                resultSet.getObject("lease_token", UUID.class)))
                        : Optional.empty(),
                workerName, leaseToken, Math.toIntExact(duration.toSeconds()));
    }

    public Optional<Lease> tryLeaseStep(UUID stepRunId, UUID workflowRunId,
            String workerName, Duration duration) {
        UUID leaseToken = UUID.randomUUID();
        String sql = """
                UPDATE step_runs
                SET status = 'RUNNING', attempt_count = attempt_count + 1,
                    leased_by = ?, lease_token = ?,
                    lease_expires_at = now() + make_interval(secs => ?),
                    started_at = COALESCE(started_at, now()), updated_at = now()
                WHERE id = ? AND workflow_run_id = ?
                  AND status = 'QUEUED' AND available_at <= now()
                  AND EXISTS (SELECT 1 FROM workflow_runs wr
                              WHERE wr.id = step_runs.workflow_run_id AND wr.status = 'RUNNING')
                RETURNING id, lease_token
                """;
        return jdbcTemplate.query(sql, resultSet -> resultSet.next()
                        ? Optional.of(new Lease(resultSet.getObject("id", UUID.class),
                                resultSet.getObject("lease_token", UUID.class)))
                        : Optional.empty(),
                workerName, leaseToken, Math.toIntExact(duration.toSeconds()), stepRunId, workflowRunId);
    }

    public record Lease(UUID stepRunId, UUID leaseToken) {}

    public boolean renewLease(UUID stepRunId, UUID leaseToken, String workerName, Duration duration) {
        int updated = jdbcTemplate.update("""
                UPDATE step_runs
                SET lease_expires_at = now() + make_interval(secs => ?), updated_at = now()
                WHERE id = ? AND status = 'RUNNING' AND lease_token = ? AND leased_by = ?
                """, Math.toIntExact(duration.toSeconds()), stepRunId, leaseToken, workerName);
        return updated == 1;
    }
}
