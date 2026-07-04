package com.taskforge.workers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.taskforge.TestcontainersConfiguration;
import com.taskforge.execution.StepCompletionService;
import com.taskforge.execution.StepExecutionPreparationService;
import com.taskforge.execution.StepExecutorRegistry;
import com.taskforge.outbox.OutboxClaimService;
import com.taskforge.outbox.OutboxPublisher;
import com.taskforge.outbox.OutboxRepository;
import com.taskforge.outbox.OutboxResultService;
import com.taskforge.queue.ReceivedTaskMessage;
import com.taskforge.queue.TaskMessage;
import com.taskforge.queue.TaskQueue;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.taskforge.observability.MetricsService;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RedisWorkerIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private OutboxRepository outboxRepository;
    @Autowired private OutboxClaimService claims;
    @Autowired private OutboxResultService results;
    @Autowired private TaskQueue queue;
    @Autowired private StringRedisTemplate redisTemplate;
    @Autowired private StepRunDao dao;
    @Autowired private StepExecutionPreparationService preparation;
    @Autowired private StepExecutorRegistry executors;
    @Autowired private StepCompletionService completion;
    @Autowired private LeaseRenewalService leaseRenewal;
    @Autowired private WorkerRegistryService workerRegistry;
    @Autowired private MetricsService metrics;

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    void setup() throws IOException {
        outboxRepository.deleteAll();
        redisTemplate.delete("taskforge:step-tasks");
        calls.set(0);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/execute", this::respond);
        server.start();
    }

    @AfterEach
    void cleanup() { server.stop(0); }

    @Test
    void reclaimsPendingDeliveryAndDeduplicatesASecondMessage() throws Exception {
        Bootstrap bootstrap = bootstrapProject();
        String workflowKey = "redis_flow";
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/execute";
        createWorkflow(bootstrap, workflowKey, url);
        RunIds run = trigger(bootstrap, workflowKey);

        OutboxPublisher publisher = new OutboxPublisher(claims, results, queue, objectMapper, 10, metrics);
        assertThat(publisher.publishBatch()).isEqualTo(1);
        ReceivedTaskMessage abandoned = queue.poll("dead-worker", Duration.ofSeconds(1)).orElseThrow();
        assertThat(abandoned.taskMessage().stepRunId()).isEqualTo(run.stepRunId());
        queue.publish(new TaskMessage(run.stepRunId(), run.runId()));
        Thread.sleep(20);

        RedisWorkflowWorker worker = new RedisWorkflowWorker(
                queue, dao, preparation, executors, completion, leaseRenewal, workerRegistry,
                120, 10, 1);
        assertThat(worker.processOne()).isTrue();
        assertThat(worker.processOne()).isTrue();
        assertThat(calls).hasValue(1);

        JsonNode response = objectMapper.readTree(mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        "/api/v1/workflow-runs/{runId}", run.runId())
                                .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(response.get("status").stringValue()).isEqualTo("SUCCEEDED");
        assertThat(response.get("steps").get(0).get("attemptCount").intValue()).isEqualTo(1);
        assertThat(redisTemplate.opsForStream().pending("taskforge:step-tasks", "taskforge-workers")
                .getTotalPendingMessages()).isZero();

        redisTemplate.opsForStream().add("taskforge:step-tasks", java.util.Map.of("bad", "payload"));
        assertThat(worker.processOne()).isTrue();
        assertThat(redisTemplate.opsForStream().pending("taskforge:step-tasks", "taskforge-workers")
                .getTotalPendingMessages()).isZero();
    }

    private Bootstrap bootstrapProject() throws Exception {
        String key = "redis_" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Redis test\",\"key\":\"" + key + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsByteArray());
        return new Bootstrap(UUID.fromString(body.get("id").stringValue()), body.get("apiKey").stringValue());
    }

    private void createWorkflow(Bootstrap bootstrap, String key, String url) throws Exception {
        String definition = """
                {"key":"%s","name":"Redis workflow","startStep":"execute","steps":[
                {"key":"execute","name":"Execute","type":"HTTP","nextStep":null,
                "config":{"method":"POST","url":"%s"},
                "retryPolicy":{"maxAttempts":1,"backoffType":"FIXED","initialDelaySeconds":0,"maxDelaySeconds":0},
                "timeoutSeconds":10}]}
                """.formatted(key, url);
        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", bootstrap.projectId())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content(definition))
                .andExpect(status().isCreated());
    }

    private RunIds trigger(Bootstrap bootstrap, String key) throws Exception {
        MvcResult result = mockMvc.perform(post(
                                "/api/v1/projects/{projectId}/workflows/{workflowKey}/runs",
                                bootstrap.projectId(), key)
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsByteArray());
        return new RunIds(UUID.fromString(body.get("id").stringValue()),
                UUID.fromString(body.get("steps").get(0).get("id").stringValue()));
    }

    private void respond(HttpExchange exchange) throws IOException {
        calls.incrementAndGet();
        byte[] body = "{\"delivered\":true}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private record Bootstrap(UUID projectId, String apiKey) {}
    private record RunIds(UUID runId, UUID stepRunId) {}
}
