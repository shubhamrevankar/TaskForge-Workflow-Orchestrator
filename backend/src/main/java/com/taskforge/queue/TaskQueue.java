package com.taskforge.queue;

import java.time.Duration;
import java.util.Optional;

public interface TaskQueue {
    String publish(TaskMessage message);
    Optional<ReceivedTaskMessage> poll(String workerName, Duration blockTimeout);
    Optional<ReceivedTaskMessage> claimStale(String workerName, Duration minimumIdleTime);
    void acknowledge(String messageId);
}
