package com.taskforge.execution;

import com.taskforge.workflows.domain.enums.StepType;
import org.springframework.stereotype.Component;

@Component
public class ManualApprovalStepExecutor implements StepExecutor {
    @Override public StepType supports() { return StepType.MANUAL_APPROVAL; }
    @Override public StepExecutionResult execute(StepExecutionContext context) {
        return StepExecutionResult.waitingForApproval();
    }
}
