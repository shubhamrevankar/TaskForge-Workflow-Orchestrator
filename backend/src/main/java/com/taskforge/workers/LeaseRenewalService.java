package com.taskforge.workers;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

@Service
public class LeaseRenewalService {
    private final StepRunDao dao;
    private final ScheduledExecutorService executor;

    public LeaseRenewalService(StepRunDao dao, ScheduledExecutorService executor) {
        this.dao = dao;
        this.executor = executor;
    }

    public Renewal begin(UUID stepRunId, UUID leaseToken, String workerName, Duration leaseDuration) {
        long intervalMillis = Math.max(100, leaseDuration.toMillis() / 3);
        ScheduledFuture<?> future = executor.scheduleAtFixedRate(
                () -> dao.renewLease(stepRunId, leaseToken, workerName, leaseDuration),
                intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
        return () -> future.cancel(false);
    }

    @FunctionalInterface
    public interface Renewal extends AutoCloseable {
        @Override void close();
    }
}
