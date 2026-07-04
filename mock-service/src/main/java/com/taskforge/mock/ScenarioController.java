package com.taskforge.mock;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/control/scenarios")
public class ScenarioController {
    private final ScenarioService service;
    public ScenarioController(ScenarioService service) { this.service = service; }

    @PutMapping("/{endpoint}")
    public ScenarioResponse configure(@PathVariable String endpoint, @Valid @RequestBody ScenarioRequest request) {
        ScenarioService.Scenario scenario = service.configure(
                endpoint, request.mode(), request.failures(), request.delayMs(), request.responseBytes());
        return ScenarioResponse.from(endpoint, scenario);
    }

    @DeleteMapping
    public void reset() { service.reset(); }

    public record ScenarioRequest(@NotNull ScenarioMode mode, @Min(0) @Max(1000) int failures,
            @Min(0) @Max(120000) long delayMs, @Min(0) @Max(5000000) int responseBytes) {}
    public record ScenarioResponse(String endpoint, ScenarioMode mode, int failures,
            long delayMs, int responseBytes, int calls) {
        static ScenarioResponse from(String endpoint, ScenarioService.Scenario scenario) {
            return new ScenarioResponse(endpoint, scenario.mode(), scenario.failures(), scenario.delayMs(),
                    scenario.responseBytes(), scenario.calls().get());
        }
    }
}
