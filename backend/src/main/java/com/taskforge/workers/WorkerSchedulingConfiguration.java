package com.taskforge.workers;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class WorkerSchedulingConfiguration {
    @Bean(destroyMethod = "shutdownNow")
    ScheduledExecutorService leaseRenewalExecutor() {
        return Executors.newScheduledThreadPool(2, Thread.ofPlatform().name("lease-renewal-", 0).factory());
    }
}
