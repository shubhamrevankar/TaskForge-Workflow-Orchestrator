package com.taskforge.outbox;

import com.taskforge.common.exception.NotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxResultService {
    private final OutboxRepository repository;
    private final Clock clock;

    public OutboxResultService(OutboxRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void published(UUID id) {
        OutboxMessage message = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Outbox message not found"));
        if (message.getStatus() == OutboxStatus.PROCESSING) message.markPublished(Instant.now(clock));
    }

    @Transactional
    public void failed(UUID id) {
        OutboxMessage message = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Outbox message not found"));
        if (message.getStatus() != OutboxStatus.PROCESSING) return;
        Instant now = Instant.now(clock);
        long delay = Math.min(300, 1L << Math.min(message.getAttempts() - 1, 8));
        message.reschedule(now, now.plus(Duration.ofSeconds(delay)));
    }
}
