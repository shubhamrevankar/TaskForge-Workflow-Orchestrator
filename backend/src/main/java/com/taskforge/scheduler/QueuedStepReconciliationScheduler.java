package com.taskforge.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "taskforge.recovery.scheduler-enabled", havingValue = "true")
public class QueuedStepReconciliationScheduler {
    private final QueuedStepReconciliationService service;

    public QueuedStepReconciliationScheduler(QueuedStepReconciliationService service) { this.service = service; }

    @Scheduled(fixedDelayString = "${taskforge.recovery.reconciliation-delay-ms:10000}")
    public int reconcile() { return service.reconcile(); }
}
