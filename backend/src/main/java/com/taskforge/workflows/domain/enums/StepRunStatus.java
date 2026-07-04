package com.taskforge.workflows.domain.enums;

public enum StepRunStatus {
    PENDING,
    QUEUED,
    RUNNING,
    SUCCEEDED,
    FAILED,
    RETRY_SCHEDULED,
    WAITING_FOR_APPROVAL,
    DEAD_LETTERED,
    CANCELLED
}
