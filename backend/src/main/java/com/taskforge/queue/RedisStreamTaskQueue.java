package com.taskforge.queue;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import com.taskforge.observability.MetricsService;

@Component
public class RedisStreamTaskQueue implements TaskQueue {
    private final StringRedisTemplate redisTemplate;
    private final String streamKey;
    private final String consumerGroup;
    private volatile boolean groupReady;
    private final MetricsService metrics;

    public RedisStreamTaskQueue(StringRedisTemplate redisTemplate,
            @Value("${taskforge.queue.stream-key:taskforge:step-tasks}") String streamKey,
            @Value("${taskforge.queue.consumer-group:taskforge-workers}") String consumerGroup,
            MetricsService metrics) {
        this.redisTemplate = redisTemplate;
        this.streamKey = streamKey;
        this.consumerGroup = consumerGroup;
        this.metrics = metrics;
    }

    @Override
    public String publish(TaskMessage message) {
        RecordId id = redisTemplate.opsForStream().add(StreamRecords.newRecord()
                .in(streamKey)
                .ofMap(Map.of(
                        "version", Integer.toString(message.version()),
                        "stepRunId", message.stepRunId().toString(),
                        "workflowRunId", message.workflowRunId().toString())));
        if (id == null) throw new IllegalStateException("Redis did not return a stream record id");
        metrics.queuePublished();
        return id.getValue();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<ReceivedTaskMessage> poll(String workerName, Duration blockTimeout) {
        ensureGroup();
        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream().read(
                Consumer.from(consumerGroup, workerName),
                StreamReadOptions.empty().count(1).block(blockTimeout),
                StreamOffset.create(streamKey, ReadOffset.lastConsumed()));
        if (records == null || records.isEmpty()) return Optional.empty();
        return Optional.of(parse(records.getFirst()));
    }

    @Override
    public Optional<ReceivedTaskMessage> claimStale(String workerName, Duration minimumIdleTime) {
        ensureGroup();
        PendingMessages pending = redisTemplate.opsForStream().pending(
                streamKey, consumerGroup, Range.unbounded(), 1, minimumIdleTime);
        if (pending.isEmpty()) return Optional.empty();
        List<MapRecord<String, Object, Object>> claimed = redisTemplate.opsForStream().claim(
                streamKey, consumerGroup, workerName, minimumIdleTime, pending.get(0).getId());
        if (claimed == null || claimed.isEmpty()) return Optional.empty();
        return Optional.of(parse(claimed.getFirst()));
    }

    private ReceivedTaskMessage parse(MapRecord<String, Object, Object> record) {
        Map<Object, Object> values = record.getValue();
        try {
            int version = Integer.parseInt(String.valueOf(values.get("version")));
            if (version != 1) throw new IllegalArgumentException("Unsupported task version " + version);
            TaskMessage message = new TaskMessage(
                    java.util.UUID.fromString(String.valueOf(values.get("stepRunId"))),
                    java.util.UUID.fromString(String.valueOf(values.get("workflowRunId"))),
                    version);
            return new ReceivedTaskMessage(record.getId().getValue(), message);
        } catch (RuntimeException exception) {
            throw new MalformedTaskMessageException(record.getId().getValue(), exception);
        }
    }

    @Override
    public void acknowledge(String messageId) {
        redisTemplate.opsForStream().acknowledge(streamKey, consumerGroup, messageId);
    }

    private void ensureGroup() {
        if (groupReady) return;
        synchronized (this) {
            if (groupReady) return;
            try {
                redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.from("0-0"), consumerGroup);
            } catch (RedisSystemException exception) {
                String message = deepestMessage(exception);
                if (message.contains("BUSYGROUP")) {
                    groupReady = true;
                    return;
                }
                if (!message.contains("requires the key to exist")) throw exception;
                RecordId bootstrap = redisTemplate.opsForStream().add(
                        StreamRecords.newRecord().in(streamKey).ofMap(Map.of("bootstrap", "true")));
                redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.latest(), consumerGroup);
                if (bootstrap != null) redisTemplate.opsForStream().delete(streamKey, bootstrap);
            }
            groupReady = true;
        }
    }

    private String deepestMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return String.valueOf(current.getMessage());
    }
}
