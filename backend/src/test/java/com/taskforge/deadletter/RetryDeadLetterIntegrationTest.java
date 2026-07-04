package com.taskforge.deadletter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.taskforge.TestcontainersConfiguration;
import com.taskforge.execution.StepCompletionService;
import com.taskforge.execution.StepExecutionPreparationService;
import com.taskforge.execution.StepExecutorRegistry;
import com.taskforge.scheduler.RetryScheduleService;
import com.taskforge.workers.PostgresWorkflowWorker;
import com.taskforge.workers.StepRunDao;
import com.taskforge.workers.LeaseRenewalService;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RetryDeadLetterIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private StepRunDao dao;
    @Autowired private StepExecutionPreparationService preparation;
    @Autowired private StepExecutorRegistry executors;
    @Autowired private StepCompletionService completion;
    @Autowired private RetryScheduleService retryScheduleService;
    @Autowired private LeaseRenewalService leaseRenewal;
    @Autowired private JdbcTemplate jdbcTemplate;

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile int failuresBeforeSuccess;

    @BeforeEach
    void startServer() throws IOException {
        calls.set(0);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/operation", this::respond);
        server.start();
    }

    @AfterEach
    void stopServer() { server.stop(0); }

    @Test
    void retriesTwiceThenSucceeds() throws Exception {
        failuresBeforeSuccess = 2;
        Bootstrap bootstrap = bootstrap("retry");
        createWorkflow(bootstrap, "eventual", 3);
        UUID runId = trigger(bootstrap, "eventual");

        poll(runId);
        assertThat(retryScheduleService.requeueDue()).isEqualTo(1);
        poll(runId);
        assertThat(retryScheduleService.requeueDue()).isEqualTo(1);
        poll(runId);

        JsonNode run = getRun(bootstrap, runId);
        assertThat(run.get("status").stringValue()).isEqualTo("SUCCEEDED");
        assertThat(run.get("steps").get(0).get("attemptCount").intValue()).isEqualTo(3);
        assertThat(calls).hasValue(3);
        JsonNode events = getEvents(bootstrap, runId);
        assertThat(events.toString()).contains("STEP_RETRY_SCHEDULED", "STEP_REQUEUED", "WORKFLOW_SUCCEEDED");
    }

    @Test
    void deadLettersAfterExhaustionThenReplaysAsNewStepRun() throws Exception {
        failuresBeforeSuccess = Integer.MAX_VALUE;
        Bootstrap bootstrap = bootstrap("dead");
        createWorkflow(bootstrap, "exhaust", 2);
        UUID runId = trigger(bootstrap, "exhaust");
        poll(runId);
        assertThat(retryScheduleService.requeueDue()).isEqualTo(1);
        poll(runId);

        JsonNode run = getRun(bootstrap, runId);
        assertThat(run.get("status").stringValue()).isEqualTo("FAILED");
        assertThat(run.get("steps").get(0).get("status").stringValue()).isEqualTo("DEAD_LETTERED");
        JsonNode dead = objectMapper.readTree(mockMvc.perform(get(
                                "/api/v1/projects/{projectId}/dead-letter-steps", bootstrap.projectId())
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()).get(0);

        failuresBeforeSuccess = 0;
        mockMvc.perform(post("/api/v1/dead-letter-steps/{id}/replay", dead.get("id").stringValue())
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk());
        poll(runId);
        JsonNode replayed = getRun(bootstrap, runId);
        assertThat(replayed.get("status").stringValue()).isEqualTo("SUCCEEDED");
        assertThat(replayed.get("steps").size()).isEqualTo(2);
        assertThat(replayed.get("steps").get(1).get("attemptCount").intValue()).isEqualTo(1);

        mockMvc.perform(post("/api/v1/dead-letter-steps/{id}/replay", dead.get("id").stringValue())
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isConflict());
    }

    private void poll(UUID runId) throws InterruptedException {
        PostgresWorkflowWorker worker = new PostgresWorkflowWorker(
                dao, preparation, executors, completion, leaseRenewal, 120);
        for (int attempt = 0; attempt < 50; attempt++) {
            var ids = jdbcTemplate.queryForList(
                    "SELECT id FROM step_runs WHERE workflow_run_id = ? AND status = 'QUEUED' ORDER BY created_at",
                    UUID.class, runId);
            if (!ids.isEmpty() && worker.processStep(ids.getFirst(), runId)) return;
            Thread.sleep(10);
        }
        throw new AssertionError("No queued step was claimed");
    }

    private Bootstrap bootstrap(String prefix) throws Exception {
        String key = prefix + "_" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult response = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Retry test\",\"key\":\"" + key + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode json = objectMapper.readTree(response.getResponse().getContentAsByteArray());
        return new Bootstrap(UUID.fromString(json.get("id").stringValue()), json.get("apiKey").stringValue());
    }

    private void createWorkflow(Bootstrap bootstrap, String key, int maxAttempts) throws Exception {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/operation";
        String json = """
                {"key":"%s","name":"Retry","startStep":"operation","steps":[
                {"key":"operation","name":"Operation","type":"HTTP","nextStep":null,
                "config":{"method":"POST","url":"%s"},
                "retryPolicy":{"maxAttempts":%d,"backoffType":"EXPONENTIAL","initialDelaySeconds":0,"maxDelaySeconds":0},
                "timeoutSeconds":10}]}
                """.formatted(key, url, maxAttempts);
        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", bootstrap.projectId())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    private UUID trigger(Bootstrap bootstrap, String key) throws Exception {
        MvcResult response = mockMvc.perform(post(
                                "/api/v1/projects/{projectId}/workflows/{key}/runs", bootstrap.projectId(), key)
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andReturn();
        return UUID.fromString(objectMapper.readTree(response.getResponse().getContentAsByteArray())
                .get("id").stringValue());
    }

    private JsonNode getRun(Bootstrap bootstrap, UUID runId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/v1/workflow-runs/{id}", runId)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    private JsonNode getEvents(Bootstrap bootstrap, UUID runId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/v1/workflow-runs/{id}/events", runId)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    private void respond(HttpExchange exchange) throws IOException {
        int call = calls.incrementAndGet();
        int status = call <= failuresBeforeSuccess ? 503 : 200;
        byte[] body = (status == 200 ? "{\"ok\":true}" : "{\"error\":true}")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private record Bootstrap(UUID projectId, String apiKey) {}
}
