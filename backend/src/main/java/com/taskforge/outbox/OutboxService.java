package com.taskforge.outbox;

import com.taskforge.queue.TaskMessage;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class OutboxService {
    public static final String STEP_TASK = "STEP_TASK";
    private final OutboxRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxService(OutboxRepository repository, ObjectMapper objectMapper, Clock clock) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public OutboxMessage enqueueStep(TaskMessage message) {
        return repository.save(OutboxMessage.pending(
                STEP_TASK, objectMapper.valueToTree(message), Instant.now(clock)));
    }
}
