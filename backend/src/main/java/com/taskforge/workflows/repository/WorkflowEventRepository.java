package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.WorkflowEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowEventRepository extends JpaRepository<WorkflowEvent, UUID> {
    List<WorkflowEvent> findAllByWorkflowRunIdOrderBySequenceNumberAsc(UUID workflowRunId);
}
