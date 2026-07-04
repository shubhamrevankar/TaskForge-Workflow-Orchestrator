package com.taskforge.deadletter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DeadLetterService {
    private final DeadLetterRepository repository;

    public DeadLetterService(DeadLetterRepository repository) { this.repository = repository; }

    public DeadLetterStep create(UUID projectId, UUID runId, UUID stepRunId,
            String reason, String error, Instant now) {
        return repository.save(DeadLetterStep.create(projectId, runId, stepRunId, reason, error, now));
    }

    public List<DeadLetterStep> list(UUID projectId) {
        return repository.findAllByProjectIdOrderByCreatedAtDesc(projectId);
    }

    public DeadLetterStep get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new com.taskforge.common.exception.NotFoundException("Dead-letter step not found"));
    }
}
