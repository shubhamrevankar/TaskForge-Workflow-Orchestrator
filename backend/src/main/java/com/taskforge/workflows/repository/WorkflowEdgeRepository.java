package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.WorkflowEdge;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowEdgeRepository extends JpaRepository<WorkflowEdge, UUID> {
    List<WorkflowEdge> findAllByWorkflowVersionId(UUID workflowVersionId);
    List<WorkflowEdge> findAllByWorkflowVersionIdAndSourceStepKey(UUID workflowVersionId, String sourceStepKey);
    List<WorkflowEdge> findAllByWorkflowVersionIdAndTargetStepKey(UUID workflowVersionId, String targetStepKey);
}
