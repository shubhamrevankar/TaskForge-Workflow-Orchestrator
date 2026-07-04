package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.WorkflowDefinition;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowDefinitionRepository extends JpaRepository<WorkflowDefinition, UUID> {
    Optional<WorkflowDefinition> findByProjectIdAndKey(UUID projectId, String key);
    List<WorkflowDefinition> findAllByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
