package com.taskforge.outbox;

import com.taskforge.queue.TaskMessage;
import com.taskforge.queue.TaskQueue;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import com.taskforge.observability.MetricsService;

@Component
@ConditionalOnProperty(name = "taskforge.outbox.publisher-enabled", havingValue = "true")
public class OutboxPublisher {
    private final OutboxClaimService claims;
    private final OutboxResultService results;
    private final TaskQueue queue;
    private final ObjectMapper objectMapper;
    private final int batchSize;
    private final MetricsService metrics;

    public OutboxPublisher(OutboxClaimService claims, OutboxResultService results, TaskQueue queue,
            ObjectMapper objectMapper, @Value("${taskforge.outbox.batch-size:50}") int batchSize,
            MetricsService metrics) {
        this.claims = claims;
        this.results = results;
        this.queue = queue;
        this.objectMapper = objectMapper;
        this.batchSize = batchSize;
        this.metrics = metrics;
    }

    @Scheduled(fixedDelayString = "${taskforge.outbox.publish-delay-ms:500}")
    public void scheduledPublish() { publishBatch(); }

    public int publishBatch() {
        List<OutboxMessage> messages = claims.claim(batchSize);
        int published = 0;
        for (OutboxMessage message : messages) {
            try {
                if (!OutboxService.STEP_TASK.equals(message.getMessageType()) || message.getPayloadVersion() != 1) {
                    throw new IllegalArgumentException("Unsupported outbox message type or version");
                }
                queue.publish(objectMapper.treeToValue(message.getPayloadJson(), TaskMessage.class));
                results.published(message.getId());
                published++;
            } catch (RuntimeException exception) {
                metrics.outboxPublishFailed();
                results.failed(message.getId());
            }
        }
        return published;
    }
}
