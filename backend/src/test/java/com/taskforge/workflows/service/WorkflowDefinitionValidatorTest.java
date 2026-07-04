package com.taskforge.workflows.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.taskforge.common.exception.ValidationException;
import com.taskforge.workflows.api.dto.CreateStepRequest;
import com.taskforge.workflows.api.dto.CreateEdgeRequest;
import com.taskforge.workflows.api.dto.CreateWorkflowRequest;
import com.taskforge.workflows.api.dto.RetryPolicyRequest;
import com.taskforge.workflows.domain.enums.BackoffType;
import com.taskforge.workflows.domain.enums.StepType;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class WorkflowDefinitionValidatorTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final WorkflowDefinitionValidator validator = new WorkflowDefinitionValidator();

    @Test
    void acceptsACompleteLinearWorkflow() {
        CreateWorkflowRequest request = workflow(List.of(
                http("first", "second"),
                http("second", null)));
        assertDoesNotThrow(() -> validator.validate(request));
    }

    @Test
    void rejectsDuplicateMissingCyclicAndDisconnectedSteps() {
        assertInvalid(workflow(List.of(http("first", null), http("first", null))), "Duplicate");
        assertInvalid(workflow(List.of(http("first", "missing"))), "missing next step");
        assertInvalid(workflow(List.of(http("first", "second"), http("second", "first"))), "cycle");
        assertInvalid(workflow(List.of(http("first", null), http("orphan", null))), "unreachable");
    }

    @Test
    void rejectsEmbeddedSecretsAndInvalidRetryRange() {
        CreateStepRequest secret = new CreateStepRequest("first", "First", StepType.HTTP, null,
                objectMapper.readTree("{\"method\":\"POST\",\"url\":\"https://example.com\",\"token\":\"bad\"}"),
                retry(), 30);
        assertInvalid(workflow(List.of(secret)), "must not embed secret");

        CreateStepRequest invalidRetry = new CreateStepRequest("first", "First", StepType.HTTP, null,
                objectMapper.readTree("{\"method\":\"POST\",\"url\":\"https://example.com\"}"),
                new RetryPolicyRequest(3, BackoffType.FIXED, 10, 5), 30);
        assertInvalid(workflow(List.of(invalidRetry)), "maxDelaySeconds");
    }

    @Test
    void validatesConnectedAcyclicGraphs() {
        List<CreateStepRequest> steps = List.of(http("first", null), http("left", null),
                http("right", null), http("join", null));
        CreateWorkflowRequest diamond = new CreateWorkflowRequest("dag", "DAG", null, "first", steps,
                List.of(new CreateEdgeRequest("first", "left"), new CreateEdgeRequest("first", "right"),
                        new CreateEdgeRequest("left", "join"), new CreateEdgeRequest("right", "join")));
        assertDoesNotThrow(() -> validator.validate(diamond));

        CreateWorkflowRequest cyclic = new CreateWorkflowRequest("dag", "DAG", null, "first", steps,
                List.of(new CreateEdgeRequest("first", "left"), new CreateEdgeRequest("left", "right"),
                        new CreateEdgeRequest("right", "left"), new CreateEdgeRequest("right", "join")));
        assertInvalid(cyclic, "cyclic or disconnected");
    }

    private CreateWorkflowRequest workflow(List<CreateStepRequest> steps) {
        return new CreateWorkflowRequest("test_workflow", "Test workflow", null, "first", steps);
    }

    private CreateStepRequest http(String key, String next) {
        return new CreateStepRequest(key, key, StepType.HTTP, next,
                objectMapper.readTree("{\"method\":\"POST\",\"url\":\"https://example.com\"}"), retry(), 30);
    }

    private RetryPolicyRequest retry() {
        return new RetryPolicyRequest(3, BackoffType.EXPONENTIAL, 1, 10);
    }

    private void assertInvalid(CreateWorkflowRequest request, String message) {
        assertThatThrownBy(() -> validator.validate(request))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining(message);
    }
}
