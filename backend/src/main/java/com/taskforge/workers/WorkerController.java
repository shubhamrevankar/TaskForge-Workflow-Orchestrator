package com.taskforge.workers;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/workers")
public class WorkerController {
    private final WorkerRegistryService service;
    private final Clock clock;

    public WorkerController(WorkerRegistryService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @GetMapping
    public List<WorkerResponse> list() {
        Instant now = Instant.now(clock);
        return service.list().stream().map(worker -> {
            long age = Math.max(0, Duration.between(worker.getLastHeartbeatAt(), now).toSeconds());
            return new WorkerResponse(worker.getId(), worker.getWorkerName(), worker.getStatus(),
                    worker.getLastHeartbeatAt(), age, age > 30, worker.getCurrentStepRunId());
        }).toList();
    }

    public record WorkerResponse(UUID id, String name, String status, Instant lastHeartbeatAt,
            long heartbeatAgeSeconds, boolean stale, UUID currentStepRunId) {}
}
