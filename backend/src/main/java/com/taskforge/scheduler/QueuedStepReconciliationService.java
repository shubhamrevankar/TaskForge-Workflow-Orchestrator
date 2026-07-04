package com.taskforge.scheduler;

import com.taskforge.outbox.OutboxService;
import com.taskforge.queue.TaskMessage;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QueuedStepReconciliationService {
    private final JdbcTemplate jdbcTemplate;
    private final OutboxService outboxService;
    private final int batchSize;

    public QueuedStepReconciliationService(JdbcTemplate jdbcTemplate, OutboxService outboxService,
            @Value("${taskforge.recovery.reconciliation-batch-size:50}") int batchSize) {
        this.jdbcTemplate = jdbcTemplate;
        this.outboxService = outboxService;
        this.batchSize = batchSize;
    }

    @Transactional
    public int reconcile() {
        List<TaskMessage> missing = jdbcTemplate.query("""
                SELECT sr.id AS step_run_id, sr.workflow_run_id
                FROM step_runs sr
                JOIN workflow_runs wr ON wr.id = sr.workflow_run_id
                WHERE sr.status = 'QUEUED' AND wr.status = 'RUNNING'
                  AND NOT EXISTS (
                    SELECT 1 FROM outbox_messages om
                    WHERE om.message_type = 'STEP_TASK'
                      AND om.status IN ('PENDING', 'PROCESSING')
                      AND om.payload_json ->> 'stepRunId' = sr.id::text
                  )
                ORDER BY sr.created_at, sr.id
                FOR UPDATE OF sr SKIP LOCKED
                LIMIT ?
                """, (resultSet, rowNumber) -> new TaskMessage(
                resultSet.getObject("step_run_id", UUID.class),
                resultSet.getObject("workflow_run_id", UUID.class)), batchSize);
        missing.forEach(outboxService::enqueueStep);
        return missing.size();
    }
}
