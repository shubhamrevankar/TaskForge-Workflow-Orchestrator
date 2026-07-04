package com.taskforge.workflows.service;

import tools.jackson.databind.JsonNode;
import com.taskforge.common.exception.ValidationException;
import com.taskforge.workflows.api.dto.CreateStepRequest;
import com.taskforge.workflows.api.dto.CreateEdgeRequest;
import com.taskforge.workflows.api.dto.CreateWorkflowRequest;
import com.taskforge.workflows.api.dto.RetryPolicyRequest;
import com.taskforge.workflows.domain.enums.StepType;
import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class WorkflowDefinitionValidator {
    private static final Set<String> SECRET_NAMES = Set.of("authorization", "apikey", "api_key", "token", "password", "secret");

    public void validate(CreateWorkflowRequest request) {
        Map<String, CreateStepRequest> byKey = new HashMap<>();
        for (CreateStepRequest step : request.steps()) {
            if (byKey.put(step.key(), step) != null) {
                fail("Duplicate step key: " + step.key());
            }
            validateStep(step);
        }
        if (request.edges() != null && !request.edges().isEmpty()) {
            validateGraph(request, byKey);
            return;
        }
        if (!byKey.containsKey(request.startStep())) {
            fail("Start step does not exist: " + request.startStep());
        }
        for (CreateStepRequest step : request.steps()) {
            if (step.nextStep() != null && !byKey.containsKey(step.nextStep())) {
                fail("Step " + step.key() + " references missing next step " + step.nextStep());
            }
        }

        Set<String> visited = new HashSet<>();
        String current = request.startStep();
        int terminals = 0;
        while (current != null) {
            if (!visited.add(current)) {
                fail("Workflow contains a cycle at step " + current);
            }
            CreateStepRequest step = byKey.get(current);
            if (step.nextStep() == null) {
                terminals++;
            }
            current = step.nextStep();
        }
        if (visited.size() != byKey.size()) {
            fail("Workflow contains unreachable or disconnected steps");
        }
        if (terminals != 1) {
            fail("A v1 workflow must have exactly one terminal step");
        }
    }

    private void validateGraph(CreateWorkflowRequest request, Map<String, CreateStepRequest> byKey) {
        Map<String, List<String>> outgoing = new HashMap<>();
        Map<String, Integer> incoming = new HashMap<>();
        byKey.keySet().forEach(key -> { outgoing.put(key, new ArrayList<>()); incoming.put(key, 0); });
        Set<String> unique = new HashSet<>();
        for (CreateEdgeRequest edge : request.edges()) {
            if (!byKey.containsKey(edge.source()) || !byKey.containsKey(edge.target())) {
                fail("Edge references a missing step: " + edge.source() + " -> " + edge.target());
            }
            if (!unique.add(edge.source() + "\u0000" + edge.target())) fail("Duplicate workflow edge");
            outgoing.get(edge.source()).add(edge.target());
            incoming.compute(edge.target(), (ignored, count) -> count + 1);
        }
        if (incoming.get(request.startStep()) != 0) fail("Start step must not have predecessors");
        if (incoming.entrySet().stream().filter(entry -> entry.getValue() == 0).count() != 1) {
            fail("A DAG must have exactly one root");
        }
        Map<String, Integer> remaining = new HashMap<>(incoming);
        ArrayDeque<String> ready = new ArrayDeque<>();
        remaining.forEach((key, count) -> { if (count == 0) ready.add(key); });
        int visited = 0;
        while (!ready.isEmpty()) {
            String source = ready.remove(); visited++;
            for (String target : outgoing.get(source)) {
                int count = remaining.compute(target, (ignored, value) -> value - 1);
                if (count == 0) ready.add(target);
            }
        }
        if (visited != byKey.size()) fail("Workflow graph is cyclic or disconnected");
    }

    private void validateStep(CreateStepRequest step) {
        RetryPolicyRequest retry = step.retryPolicy();
        if (retry.maxDelaySeconds() < retry.initialDelaySeconds()) {
            fail("Step " + step.key() + " has maxDelaySeconds below initialDelaySeconds");
        }
        rejectSecrets(step.config(), step.key());
        switch (step.type()) {
            case HTTP -> validateHttp(step);
            case DELAY -> {
                requirePositiveInteger(step, "durationSeconds");
                if (step.nextStep() == null) fail("Delay step " + step.key() + " must have a next step");
            }
            case MANUAL_APPROVAL -> requireText(step, "approvalRole");
        }
    }

    private void validateHttp(CreateStepRequest step) {
        String method = requireText(step, "method").toUpperCase(Locale.ROOT);
        if (!Set.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(method)) {
            fail("Step " + step.key() + " uses unsupported HTTP method " + method);
        }
        String url = requireText(step, "url");
        try {
            URI uri = URI.create(url);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null) {
                fail("Step " + step.key() + " must use an absolute HTTP(S) URL");
            }
        } catch (IllegalArgumentException exception) {
            fail("Step " + step.key() + " contains an invalid URL");
        }
    }

    private String requireText(CreateStepRequest step, String field) {
        JsonNode value = step.config().get(field);
        if (value == null || !value.isString() || value.stringValue().isBlank()) {
            fail("Step " + step.key() + " requires text config field " + field);
        }
        return value.stringValue();
    }

    private void requirePositiveInteger(CreateStepRequest step, String field) {
        JsonNode value = step.config().get(field);
        if (value == null || !value.canConvertToInt() || value.intValue() < 1 || value.intValue() > 86400) {
            fail("Step " + step.key() + " requires " + field + " between 1 and 86400");
        }
    }

    private void rejectSecrets(JsonNode node, String stepKey) {
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> field : node.properties()) {
                if (SECRET_NAMES.contains(field.getKey().toLowerCase(Locale.ROOT))) {
                    fail("Step " + stepKey + " config must not embed secret field " + field.getKey());
                }
                rejectSecrets(field.getValue(), stepKey);
            }
        } else if (node.isArray()) {
            node.forEach(child -> rejectSecrets(child, stepKey));
        }
    }

    private static void fail(String message) { throw new ValidationException(message); }
}
