package com.taskforge.execution;

import com.taskforge.workflows.domain.enums.StepType;

public interface StepExecutor {
    StepType supports();
    StepExecutionResult execute(StepExecutionContext context);
}
