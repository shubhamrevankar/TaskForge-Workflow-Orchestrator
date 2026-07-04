package com.taskforge.workflows.service;

import com.taskforge.workflows.domain.enums.BackoffType;
import com.taskforge.workflows.domain.value.RetryPolicy;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class RetryPolicyService {
    public boolean shouldRetry(int attemptCount, RetryPolicy policy, boolean retryable) {
        return retryable && attemptCount < policy.maxAttempts();
    }

    public Instant calculateNextRetryAt(Instant now, int attemptCount, RetryPolicy policy) {
        long delay = policy.initialDelaySeconds();
        if (policy.backoffType() == BackoffType.EXPONENTIAL && delay > 0) {
            int shift = Math.min(Math.max(attemptCount - 1, 0), 62);
            if (delay > Long.MAX_VALUE >> shift) delay = Long.MAX_VALUE;
            else delay <<= shift;
        }
        delay = Math.min(delay, policy.maxDelaySeconds());
        return now.plusSeconds(delay);
    }
}
