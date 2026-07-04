package com.taskforge.execution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.taskforge.TestcontainersConfiguration;
import com.taskforge.workers.PostgresWorkflowWorker;
import com.taskforge.workers.StepRunDao;
import com.taskforge.workers.LeaseRenewalService;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SequentialExecutionIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private StepRunDao stepRunDao;
    @Autowired private StepExecutionPreparationService preparation;
    @Autowired private StepExecutorRegistry executors;
    @Autowired private StepCompletionService completion;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private LeaseRenewalService leaseRenewal;

    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/first", exchange -> respond(exchange, 200, "{\"first\":true}"));
        server.createContext("/second", exchange -> respond(exchange, 200, "{\"finished\":true}"));
        server.createContext("/fail", exchange -> respond(exchange, 503, "{\"error\":\"temporary\"}"));
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void executesSequentialHttpStepsToTerminalSuccess() throws Exception {
        Bootstrap bootstrap = bootstrapProject();
        createWorkflow(bootstrap, "successful", "/first", "/second");
        UUID runId = trigger(bootstrap, "successful");
        PostgresWorkflowWorker worker = worker();

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM step_runs WHERE workflow_run_id = ? AND status = 'QUEUED'",
                Integer.class, runId)).isEqualTo(1);
        assertPolls(worker, runId);
        assertPolls(worker, runId);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                "/api/v1/workflow-runs/{runId}", runId)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.steps.length()").value(2))
                .andExpect(jsonPath("$.steps[0].attemptCount").value(1))
                .andExpect(jsonPath("$.steps[1].output.finished").value(true));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                "/api/v1/workflow-runs/{runId}/events", runId)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andExpect(jsonPath("$[7].eventType").value("WORKFLOW_SUCCEEDED"));
    }

    @Test
    void failsOnHttpErrorAndCancelsQueuedWork() throws Exception {
        Bootstrap bootstrap = bootstrapProject();
        createWorkflow(bootstrap, "failure", "/fail", null);
        UUID failedRun = trigger(bootstrap, "failure");
        assertPolls(worker(), failedRun);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                "/api/v1/workflow-runs/{runId}", failedRun)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.steps[0].errorMessage").value("HTTP status 503"));

        createWorkflow(bootstrap, "cancel_me", "/first", null);
        UUID cancelledRun = trigger(bootstrap, "cancel_me");
        mockMvc.perform(post("/api/v1/workflow-runs/{runId}/cancel", cancelledRun)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.steps[0].status").value("CANCELLED"));
    }

    private PostgresWorkflowWorker worker() {
        return new PostgresWorkflowWorker(stepRunDao, preparation, executors, completion, leaseRenewal, 120);
    }

    private void assertPolls(PostgresWorkflowWorker worker, UUID runId) throws InterruptedException {
        for (int attempt = 0; attempt < 100; attempt++) {
            var ids = jdbcTemplate.queryForList(
                    "SELECT id FROM step_runs WHERE workflow_run_id = ? AND status = 'QUEUED' ORDER BY created_at",
                    UUID.class, runId);
            if (!ids.isEmpty() && worker.processStep(ids.getFirst(), runId)) return;
            Thread.sleep(10);
        }
        throw new AssertionError("Worker did not claim a queued step within one second");
    }

    private Bootstrap bootstrapProject() throws Exception {
        String key = "exec_" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Execution test\",\"key\":\"" + key + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsByteArray());
        return new Bootstrap(UUID.fromString(body.get("id").stringValue()), body.get("apiKey").stringValue());
    }

    private void createWorkflow(Bootstrap bootstrap, String key, String firstPath, String secondPath) throws Exception {
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        String second = secondPath == null ? "" : """
                ,{"key":"second","name":"Second","type":"HTTP","nextStep":null,
                "config":{"method":"POST","url":"%s%s"},
                "retryPolicy":{"maxAttempts":1,"backoffType":"FIXED","initialDelaySeconds":0,"maxDelaySeconds":0},
                "timeoutSeconds":10}
                """.formatted(base, secondPath);
        String next = secondPath == null ? "null" : "\"second\"";
        String definition = """
                {"key":"%s","name":"Execution","startStep":"first","steps":[
                {"key":"first","name":"First","type":"HTTP","nextStep":%s,
                "config":{"method":"POST","url":"%s%s"},
                "retryPolicy":{"maxAttempts":1,"backoffType":"FIXED","initialDelaySeconds":0,"maxDelaySeconds":0},
                "timeoutSeconds":10}%s]}
                """.formatted(key, next, base, firstPath, second);
        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", bootstrap.projectId())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content(definition))
                .andExpect(status().isCreated());
    }

    private UUID trigger(Bootstrap bootstrap, String workflowKey) throws Exception {
        MvcResult result = mockMvc.perform(post(
                                "/api/v1/projects/{projectId}/workflows/{workflowKey}/runs",
                                bootstrap.projectId(), workflowKey)
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"ORD-1\"}"))
                .andExpect(status().isCreated()).andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsByteArray())
                .get("id").stringValue());
    }

    private void respond(HttpExchange exchange, int statusCode, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private record Bootstrap(UUID projectId, String apiKey) {}
}
