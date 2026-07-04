package com.taskforge.workers;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkerRegistryService {
    private final WorkerRepository repository;
    private final Clock clock;

    public WorkerRegistryService(WorkerRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void heartbeat(String name, UUID currentStepRunId) {
        Instant now = Instant.now(clock);
        WorkerRecord worker = repository.findByWorkerName(name)
                .orElseGet(() -> repository.save(WorkerRecord.active(name, now)));
        worker.heartbeat(currentStepRunId, now);
    }

    @Transactional
    public void stop(String name) {
        repository.findByWorkerName(name).ifPresent(worker -> worker.stopped(Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public List<WorkerRecord> list() { return repository.findAllByOrderByWorkerNameAsc(); }
}
