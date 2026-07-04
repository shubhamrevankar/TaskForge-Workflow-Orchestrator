package com.taskforge.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "taskforge.recovery.scheduler-enabled", havingValue = "true")
public class LeaseRecoveryScheduler {
    private final LeaseRecoveryService service;

    public LeaseRecoveryScheduler(LeaseRecoveryService service) { this.service = service; }

    @Scheduled(fixedDelayString = "${taskforge.recovery.scheduler-delay-ms:5000}")
    public int recover() { return service.recoverExpired(); }
}
