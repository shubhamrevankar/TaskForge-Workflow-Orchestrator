package com.taskforge.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "taskforge.retry.scheduler-enabled", havingValue = "true")
public class RetryScheduler {
    private final RetryScheduleService service;

    public RetryScheduler(RetryScheduleService service) { this.service = service; }

    @Scheduled(fixedDelayString = "${taskforge.retry.scheduler-delay-ms:1000}")
    public int requeueDue() {
        return service.requeueDue();
    }
}
