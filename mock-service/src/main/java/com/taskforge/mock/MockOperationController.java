package com.taskforge.mock;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MockOperationController {
    private final ScenarioService scenarios;

    public MockOperationController(ScenarioService scenarios) { this.scenarios = scenarios; }

    @PostMapping("/orders/validate")
    public ResponseEntity<?> validate(@RequestBody(required = false) Map<String, Object> body) {
        return respond("orders.validate", "validationId");
    }

    @PostMapping("/payments/charge")
    public ResponseEntity<?> charge(@RequestBody(required = false) Map<String, Object> body) {
        return respond("payments.charge", "paymentId");
    }

    @PostMapping("/inventory/reserve")
    public ResponseEntity<?> reserve(@RequestBody(required = false) Map<String, Object> body) {
        return respond("inventory.reserve", "reservationId");
    }

    @PostMapping("/email/send")
    public ResponseEntity<?> email(@RequestBody(required = false) Map<String, Object> body) {
        return respond("email.send", "messageId");
    }

    private ResponseEntity<?> respond(String endpoint, String identifier) {
        ScenarioService.Scenario scenario = scenarios.next(endpoint);
        delay(scenario);
        if (scenario.shouldFail()) {
            return ResponseEntity.status(503).body(Map.of(
                    "error", "Deterministic temporary failure", "endpoint", endpoint,
                    "call", scenario.calls().get()));
        }
        return switch (scenario.mode()) {
            case MALFORMED -> ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body("{not-json");
            case LARGE_RESPONSE -> ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("payload", "x".repeat(scenario.responseBytes())));
            default -> ResponseEntity.ok(Map.of(identifier, UUID.randomUUID().toString(),
                    "status", "OK", "endpoint", endpoint, "call", scenario.calls().get()));
        };
    }

    private void delay(ScenarioService.Scenario scenario) {
        if (scenario.mode() != ScenarioMode.DELAY && scenario.mode() != ScenarioMode.TIMEOUT) return;
        long delay = scenario.mode() == ScenarioMode.TIMEOUT
                ? Math.max(scenario.delayMs(), 65_000) : scenario.delayMs();
        try { Thread.sleep(delay); }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
    }
}
