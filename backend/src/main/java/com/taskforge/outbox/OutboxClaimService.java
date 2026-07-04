package com.taskforge.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxClaimService {
    private final OutboxRepository repository;
    private final Clock clock;

    public OutboxClaimService(OutboxRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public List<OutboxMessage> claim(int limit) {
        Instant now = Instant.now(clock);
        List<OutboxMessage> messages = repository.lockPublishable(now, limit);
        messages.forEach(message -> message.claim(now, now.plus(Duration.ofSeconds(30))));
        return List.copyOf(messages);
    }
}
