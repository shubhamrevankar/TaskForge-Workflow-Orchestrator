package com.taskforge.workflows.repository;

import com.taskforge.workflows.domain.StepRun;
import java.util.List;
import java.util.UUID;
import java.util.Collection;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StepRunRepository extends JpaRepository<StepRun, UUID> {
    List<StepRun> findAllByWorkflowRunIdOrderByCreatedAtAsc(UUID workflowRunId);
    List<StepRun> findAllByWorkflowRunIdAndStatusIn(UUID workflowRunId, Collection<StepRunStatus> statuses);
}
