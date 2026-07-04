package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.WorkflowStepDefinition;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StepDefinitionRepository extends JpaRepository<WorkflowStepDefinition, UUID> {
    List<WorkflowStepDefinition> findAllByWorkflowVersionIdOrderByCreatedAtAsc(UUID versionId);
    Optional<WorkflowStepDefinition> findByWorkflowVersionIdAndStepKey(UUID versionId, String stepKey);
}
