package com.taskforge.workers;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workers")
public class WorkerRecord {
    @Id private UUID id;
    @Column(name = "worker_name", nullable = false, unique = true) private String workerName;
    @Column(nullable = false) private String status;
    @Column(name = "last_heartbeat_at", nullable = false) private Instant lastHeartbeatAt;
    @Column(name = "current_step_run_id") private UUID currentStepRunId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected WorkerRecord() {}

    public static WorkerRecord active(String name, Instant now) {
        WorkerRecord worker = new WorkerRecord();
        worker.id = UUID.randomUUID();
        worker.workerName = name;
        worker.status = "ACTIVE";
        worker.lastHeartbeatAt = now;
        worker.createdAt = now;
        worker.updatedAt = now;
        return worker;
    }

    public void heartbeat(UUID currentStepRunId, Instant now) {
        status = "ACTIVE";
        this.currentStepRunId = currentStepRunId;
        lastHeartbeatAt = now;
        updatedAt = now;
    }

    public void stopped(Instant now) {
        status = "STOPPED";
        currentStepRunId = null;
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getWorkerName() { return workerName; }
    public String getStatus() { return status; }
    public Instant getLastHeartbeatAt() { return lastHeartbeatAt; }
    public UUID getCurrentStepRunId() { return currentStepRunId; }
}
