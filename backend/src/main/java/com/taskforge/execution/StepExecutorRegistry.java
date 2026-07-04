package com.taskforge.execution;

import com.taskforge.common.exception.ValidationException;
import com.taskforge.workflows.domain.enums.StepType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class StepExecutorRegistry {
    private final Map<StepType, StepExecutor> executors;

    public StepExecutorRegistry(List<StepExecutor> stepExecutors) {
        Map<StepType, StepExecutor> registered = new EnumMap<>(StepType.class);
        for (StepExecutor executor : stepExecutors) {
            if (registered.put(executor.supports(), executor) != null) {
                throw new IllegalStateException("Duplicate executor for " + executor.supports());
            }
        }
        this.executors = Map.copyOf(registered);
    }

    public StepExecutor get(StepType type) {
        StepExecutor executor = executors.get(type);
        if (executor == null) throw new ValidationException("No executor registered for " + type);
        return executor;
    }
}
