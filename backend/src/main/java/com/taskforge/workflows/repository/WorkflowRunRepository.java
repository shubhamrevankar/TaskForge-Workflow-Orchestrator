package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.WorkflowRun;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowRunRepository extends JpaRepository<WorkflowRun, UUID> {
    Optional<WorkflowRun> findByProjectIdAndWorkflowDefinitionIdAndIdempotencyKey(
            UUID projectId, UUID definitionId, String idempotencyKey);
    Page<WorkflowRun> findAllByProjectId(UUID projectId, Pageable pageable);
}
