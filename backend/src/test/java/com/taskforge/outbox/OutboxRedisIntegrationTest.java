package com.taskforge.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.taskforge.TestcontainersConfiguration;
import com.taskforge.queue.ReceivedTaskMessage;
import com.taskforge.queue.TaskMessage;
import com.taskforge.queue.TaskQueue;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import com.taskforge.observability.MetricsService;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class OutboxRedisIntegrationTest {
    @Autowired private OutboxRepository repository;
    @Autowired private OutboxService outboxService;
    @Autowired private OutboxClaimService claims;
    @Autowired private OutboxResultService results;
    @Autowired private TaskQueue redisQueue;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private StringRedisTemplate redisTemplate;
    @Autowired private MetricsService metrics;

    @BeforeEach
    void clearState() {
        repository.deleteAll();
        redisTemplate.delete("taskforge:step-tasks");
    }

    @Test
    void retriesPublishFailureThenDeliversAndAcknowledgesStreamMessage() {
        TaskMessage task = new TaskMessage(UUID.randomUUID(), UUID.randomUUID());
        OutboxMessage message = outboxService.enqueueStep(task);
        TaskQueue failingQueue = new TaskQueue() {
            @Override public String publish(TaskMessage ignored) { throw new IllegalStateException("Redis unavailable"); }
            @Override public Optional<ReceivedTaskMessage> poll(String workerName, Duration timeout) { return Optional.empty(); }
            @Override public Optional<ReceivedTaskMessage> claimStale(String workerName, Duration timeout) { return Optional.empty(); }
            @Override public void acknowledge(String messageId) {}
        };
        OutboxPublisher failingPublisher = new OutboxPublisher(claims, results, failingQueue, objectMapper, 10, metrics);
        assertThat(failingPublisher.publishBatch()).isZero();
        OutboxMessage failed = repository.findById(message.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(failed.getAttempts()).isEqualTo(1);

        jdbcTemplate.update("UPDATE outbox_messages SET next_attempt_at = now() WHERE id = ?", message.getId());
        OutboxPublisher publisher = new OutboxPublisher(claims, results, redisQueue, objectMapper, 10, metrics);
        assertThat(publisher.publishBatch()).isEqualTo(1);
        assertThat(repository.findById(message.getId()).orElseThrow().getStatus())
                .isEqualTo(OutboxStatus.PUBLISHED);

        ReceivedTaskMessage received = redisQueue.poll("outbox-test-worker", Duration.ofSeconds(1)).orElseThrow();
        assertThat(received.taskMessage()).isEqualTo(task);
        redisQueue.acknowledge(received.messageId());
        Long pending = redisTemplate.opsForStream().pending("taskforge:step-tasks", "taskforge-workers")
                .getTotalPendingMessages();
        assertThat(pending).isZero();

        TaskMessage duplicateTask = new TaskMessage(UUID.randomUUID(), UUID.randomUUID());
        OutboxMessage duplicateMessage = outboxService.enqueueStep(duplicateTask);
        assertThat(claims.claim(1)).extracting(OutboxMessage::getId).containsExactly(duplicateMessage.getId());
        redisQueue.publish(duplicateTask); // Simulate crash after Redis accepted it but before DB status update.
        jdbcTemplate.update("UPDATE outbox_messages SET locked_until = now() - interval '1 second' WHERE id = ?",
                duplicateMessage.getId());
        assertThat(publisher.publishBatch()).isEqualTo(1);
        ReceivedTaskMessage firstDelivery = redisQueue.poll("outbox-test-worker", Duration.ofSeconds(1)).orElseThrow();
        ReceivedTaskMessage secondDelivery = redisQueue.poll("outbox-test-worker", Duration.ofSeconds(1)).orElseThrow();
        assertThat(firstDelivery.taskMessage()).isEqualTo(duplicateTask);
        assertThat(secondDelivery.taskMessage()).isEqualTo(duplicateTask);
        redisQueue.acknowledge(firstDelivery.messageId());
        redisQueue.acknowledge(secondDelivery.messageId());
    }
}
