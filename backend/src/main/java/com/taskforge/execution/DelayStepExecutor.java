package com.taskforge.execution;

import com.taskforge.workflows.domain.enums.StepType;
import org.springframework.stereotype.Component;

@Component
public class DelayStepExecutor implements StepExecutor {
    @Override public StepType supports() { return StepType.DELAY; }

    @Override
    public StepExecutionResult execute(StepExecutionContext context) {
        return StepExecutionResult.delay(context.stepConfig().get("durationSeconds").longValue());
    }
}
