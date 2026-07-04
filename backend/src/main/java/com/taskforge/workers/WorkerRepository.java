package com.taskforge.workers;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkerRepository extends JpaRepository<WorkerRecord, UUID> {
    Optional<WorkerRecord> findByWorkerName(String workerName);
    List<WorkerRecord> findAllByOrderByWorkerNameAsc();
}
