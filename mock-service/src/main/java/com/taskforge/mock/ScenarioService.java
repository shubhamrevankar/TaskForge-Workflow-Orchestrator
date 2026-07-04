package com.taskforge.mock;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;

@Service
public class ScenarioService {
    private final Map<String, Scenario> scenarios = new ConcurrentHashMap<>();

    public Scenario configure(String endpoint, ScenarioMode mode, int failures, long delayMs, int responseBytes) {
        Scenario scenario = new Scenario(mode, Math.max(failures, 0), Math.max(delayMs, 0),
                Math.max(responseBytes, 1024), new AtomicInteger());
        scenarios.put(endpoint, scenario);
        return scenario;
    }

    public Scenario next(String endpoint) {
        Scenario scenario = scenarios.computeIfAbsent(endpoint,
                ignored -> new Scenario(ScenarioMode.SUCCESS, 0, 0, 1024, new AtomicInteger()));
        scenario.calls().incrementAndGet();
        return scenario;
    }

    public void reset() { scenarios.clear(); }

    public record Scenario(ScenarioMode mode, int failures, long delayMs,
            int responseBytes, AtomicInteger calls) {
        public boolean shouldFail() {
            return mode == ScenarioMode.ALWAYS_FAIL
                    || (mode == ScenarioMode.FAIL_N_THEN_SUCCEED && calls.get() <= failures);
        }
    }
}
