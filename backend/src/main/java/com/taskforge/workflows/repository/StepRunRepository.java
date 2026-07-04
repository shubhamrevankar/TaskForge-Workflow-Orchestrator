package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.StepRun;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StepRunRepository extends JpaRepository<StepRun, UUID> {
    List<StepRun> findAllByWorkflowRunIdOrderByCreatedAtAsc(UUID workflowRunId);
}
