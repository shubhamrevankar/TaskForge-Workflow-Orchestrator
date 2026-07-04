package com.taskforge.execution;

import com.taskforge.workflows.domain.enums.StepType;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Component
public class HttpStepExecutor implements StepExecutor {
    private final HttpClient client;
    private final ObjectMapper objectMapper;
    private final int maxResponseBytes;

    public HttpStepExecutor(ObjectMapper objectMapper,
            @Value("${taskforge.execution.max-response-bytes:1048576}") int maxResponseBytes) {
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.objectMapper = objectMapper;
        this.maxResponseBytes = maxResponseBytes;
    }

    @Override
    public StepType supports() { return StepType.HTTP; }

    @Override
    public StepExecutionResult execute(StepExecutionContext context) {
        try {
            String method = context.stepConfig().get("method").stringValue().toUpperCase(Locale.ROOT);
            URI uri = URI.create(context.stepConfig().get("url").stringValue());
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("workflowRunId", context.workflowRunId().toString());
            payload.put("stepRunId", context.stepRunId().toString());
            payload.put("idempotencyKey", context.stepRunId() + ":" + context.attemptCount());
            payload.set("workflowInput", context.workflowInput());
            payload.set("stepInput", context.stepInput());
            HttpRequest.BodyPublisher body = SetOfBodylessMethods.contains(method)
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload));
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(context.timeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", context.stepRunId().toString())
                    .header("X-TaskForge-Operation-Key", context.stepRunId().toString())
                    .method(method, body)
                    .build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.body().length > maxResponseBytes) {
                return StepExecutionResult.failure("HTTP response exceeded configured size limit");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                boolean retryable = response.statusCode() >= 500
                        || response.statusCode() == 408 || response.statusCode() == 429;
                return retryable
                        ? StepExecutionResult.failure("HTTP status " + response.statusCode())
                        : StepExecutionResult.permanentFailure("HTTP status " + response.statusCode());
            }
            if (response.body().length == 0) {
                return StepExecutionResult.success(objectMapper.createObjectNode());
            }
            return StepExecutionResult.success(objectMapper.readTree(response.body()));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return StepExecutionResult.failure("HTTP execution interrupted");
        } catch (Exception exception) {
            return StepExecutionResult.failure(safeMessage(exception));
        }
    }

    private String safeMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null) return exception.getClass().getSimpleName();
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= 1000) return message;
        return new String(bytes, 0, 1000, StandardCharsets.UTF_8);
    }

    private static final class SetOfBodylessMethods {
        private static boolean contains(String method) {
            return "GET".equals(method) || "DELETE".equals(method);
        }
    }
}
