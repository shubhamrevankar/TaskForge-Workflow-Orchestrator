package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.WorkflowVersion;
import com.taskforge.workflows.domain.enums.WorkflowVersionStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowVersionRepository extends JpaRepository<WorkflowVersion, UUID> {
    Optional<WorkflowVersion> findByWorkflowDefinitionIdAndStatus(UUID definitionId, WorkflowVersionStatus status);
}
