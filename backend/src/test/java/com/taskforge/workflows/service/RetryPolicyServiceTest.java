package com.taskforge.workflows.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.taskforge.workflows.domain.enums.BackoffType;
import com.taskforge.workflows.domain.value.RetryPolicy;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RetryPolicyServiceTest {
    private final RetryPolicyService service = new RetryPolicyService();
    private final Instant now = Instant.parse("2026-07-04T10:00:00Z");

    @Test
    void calculatesFixedExponentialAndCappedDelays() {
        RetryPolicy fixed = new RetryPolicy(5, BackoffType.FIXED, 10, 10);
        assertThat(service.calculateNextRetryAt(now, 4, fixed)).isEqualTo(now.plusSeconds(10));

        RetryPolicy exponential = new RetryPolicy(10, BackoffType.EXPONENTIAL, 5, 60);
        assertThat(service.calculateNextRetryAt(now, 1, exponential)).isEqualTo(now.plusSeconds(5));
        assertThat(service.calculateNextRetryAt(now, 3, exponential)).isEqualTo(now.plusSeconds(20));
        assertThat(service.calculateNextRetryAt(now, 20, exponential)).isEqualTo(now.plusSeconds(60));
    }

    @Test
    void retriesOnlyRetryableFailuresWithinAttemptBudget() {
        RetryPolicy policy = new RetryPolicy(3, BackoffType.FIXED, 0, 0);
        assertThat(service.shouldRetry(1, policy, true)).isTrue();
        assertThat(service.shouldRetry(3, policy, true)).isFalse();
        assertThat(service.shouldRetry(1, policy, false)).isFalse();
    }
}
