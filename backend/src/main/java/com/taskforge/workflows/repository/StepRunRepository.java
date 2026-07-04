package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.StepRun;
import java.util.List;
import java.util.UUID;
import java.util.Collection;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;
import java.time.Instant;

public interface StepRunRepository extends JpaRepository<StepRun, UUID> {
    List<StepRun> findAllByWorkflowRunIdOrderByCreatedAtAsc(UUID workflowRunId);
    List<StepRun> findAllByWorkflowRunIdAndStepKey(UUID workflowRunId, String stepKey);
    List<StepRun> findAllByWorkflowRunIdAndStatusIn(UUID workflowRunId, Collection<StepRunStatus> statuses);

    @Query(value = """
            SELECT * FROM step_runs
            WHERE status = 'RETRY_SCHEDULED' AND next_retry_at <= :now
            ORDER BY next_retry_at, id
            FOR UPDATE SKIP LOCKED
            LIMIT :limit
            """, nativeQuery = true)
    List<StepRun> lockDueRetries(@Param("now") Instant now, @Param("limit") int limit);

    @Query(value = """
            SELECT * FROM step_runs
            WHERE status = 'RUNNING' AND lease_expires_at <= :now
            ORDER BY lease_expires_at, id
            FOR UPDATE SKIP LOCKED
            LIMIT :limit
            """, nativeQuery = true)
    List<StepRun> lockExpiredLeases(@Param("now") Instant now, @Param("limit") int limit);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StepRun s where s.id = :id")
    Optional<StepRun> findByIdForUpdate(@Param("id") UUID id);
}
