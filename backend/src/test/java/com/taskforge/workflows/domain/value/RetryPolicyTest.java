package com.taskforge.workflows.domain.value;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.taskforge.workflows.domain.enums.BackoffType;
import org.junit.jupiter.api.Test;

class RetryPolicyTest {
    @Test
    void acceptsValidBoundaryValues() {
        assertDoesNotThrow(() -> new RetryPolicy(1, BackoffType.FIXED, 0, 0));
    }

    @Test
    void rejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(0, BackoffType.FIXED, 1, 1));
        assertThrows(NullPointerException.class, () -> new RetryPolicy(1, null, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(1, BackoffType.FIXED, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new RetryPolicy(1, BackoffType.FIXED, 2, 1));
    }
}
