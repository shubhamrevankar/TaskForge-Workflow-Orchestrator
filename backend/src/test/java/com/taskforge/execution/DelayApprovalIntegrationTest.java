package com.taskforge.execution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.taskforge.TestcontainersConfiguration;
import com.taskforge.scheduler.RetryScheduleService;
import com.taskforge.workers.LeaseRenewalService;
import com.taskforge.workers.PostgresWorkflowWorker;
import com.taskforge.workers.StepRunDao;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class DelayApprovalIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private StepRunDao dao;
    @Autowired private StepExecutionPreparationService preparation;
    @Autowired private StepExecutorRegistry executors;
    @Autowired private StepCompletionService completion;
    @Autowired private LeaseRenewalService leaseRenewal;
    @Autowired private RetryScheduleService retrySchedule;
    @Autowired private JdbcTemplate jdbcTemplate;

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    void setup() throws IOException {
        calls.set(0);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/call", this::respond);
        server.start();
    }

    @AfterEach
    void cleanup() { server.stop(0); }

    @Test
    void waitsWithoutOccupyingWorkerThenApprovesAndContinues() throws Exception {
        Bootstrap bootstrap = bootstrap();
        createWorkflow(bootstrap, "approval_flow");
        UUID runId = trigger(bootstrap, "approval_flow");
        poll(runId); // HTTP
        poll(runId); // delay schedules the approval step without sleeping

        JsonNode waitingDelay = getRun(bootstrap, runId);
        assertThat(waitingDelay.get("status").stringValue()).isEqualTo("WAITING");
        JsonNode approvalStep = waitingDelay.get("steps").get(2);
        assertThat(approvalStep.get("status").stringValue()).isEqualTo("RETRY_SCHEDULED");
        jdbcTemplate.update("UPDATE step_runs SET next_retry_at = now() - interval '1 second' WHERE id = ?",
                UUID.fromString(approvalStep.get("id").stringValue()));
        assertThat(retrySchedule.requeueDue()).isEqualTo(1);
        poll(runId); // manual step moves to WAITING_FOR_APPROVAL

        JsonNode waitingApproval = getRun(bootstrap, runId);
        assertThat(waitingApproval.get("status").stringValue()).isEqualTo("WAITING");
        approvalStep = waitingApproval.get("steps").get(2);
        assertThat(approvalStep.get("status").stringValue()).isEqualTo("WAITING_FOR_APPROVAL");
        mockMvc.perform(post("/api/v1/step-runs/{id}/approve", approvalStep.get("id").stringValue())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Approved in integration test\"}"))
                .andExpect(status().isOk());
        poll(runId); // final HTTP

        JsonNode completed = getRun(bootstrap, runId);
        assertThat(completed.get("status").stringValue()).isEqualTo("SUCCEEDED");
        assertThat(completed.get("steps").size()).isEqualTo(4);
        assertThat(calls).hasValue(2);
        JsonNode events = objectMapper.readTree(mockMvc.perform(get("/api/v1/workflow-runs/{id}/events", runId)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(events.toString()).contains(
                "DELAY_SCHEDULED", "APPROVAL_REQUESTED", "APPROVAL_GRANTED", "WORKFLOW_SUCCEEDED");
    }

    @Test
    void rejectionFailsWaitingWorkflowWithoutRunningLaterSteps() throws Exception {
        Bootstrap bootstrap = bootstrap();
        createWorkflow(bootstrap, "rejected_flow");
        UUID runId = trigger(bootstrap, "rejected_flow");
        poll(runId);
        poll(runId);
        JsonNode delayed = getRun(bootstrap, runId).get("steps").get(2);
        jdbcTemplate.update("UPDATE step_runs SET next_retry_at = now() - interval '1 second' WHERE id = ?",
                UUID.fromString(delayed.get("id").stringValue()));
        retrySchedule.requeueDue();
        poll(runId);
        JsonNode approval = getRun(bootstrap, runId).get("steps").get(2);
        mockMvc.perform(post("/api/v1/step-runs/{id}/reject", approval.get("id").stringValue())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"Policy denied\"}"))
                .andExpect(status().isOk());
        JsonNode rejected = getRun(bootstrap, runId);
        assertThat(rejected.get("status").stringValue()).isEqualTo("FAILED");
        assertThat(rejected.get("steps").size()).isEqualTo(3);
        assertThat(calls).hasValue(1);
    }

    private Bootstrap bootstrap() throws Exception {
        String key = "approval_" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Approval test\",\"key\":\"" + key + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsByteArray());
        return new Bootstrap(UUID.fromString(json.get("id").stringValue()), json.get("apiKey").stringValue());
    }

    private void createWorkflow(Bootstrap bootstrap, String key) throws Exception {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/call";
        String retry = "\"retryPolicy\":{\"maxAttempts\":1,\"backoffType\":\"FIXED\","
                + "\"initialDelaySeconds\":0,\"maxDelaySeconds\":0},\"timeoutSeconds\":10";
        String json = """
                {"key":"%s","name":"Approval flow","startStep":"first","steps":[
                {"key":"first","name":"First","type":"HTTP","nextStep":"delay",
                 "config":{"method":"POST","url":"%s"},%s},
                {"key":"delay","name":"Delay","type":"DELAY","nextStep":"approval",
                 "config":{"durationSeconds":1},%s},
                {"key":"approval","name":"Approval","type":"MANUAL_APPROVAL","nextStep":"final",
                 "config":{"approvalRole":"MANAGER"},%s},
                {"key":"final","name":"Final","type":"HTTP","nextStep":null,
                 "config":{"method":"POST","url":"%s"},%s}]}
                """.formatted(key, url, retry, retry, retry, url, retry);
        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", bootstrap.projectId())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    private UUID trigger(Bootstrap bootstrap, String key) throws Exception {
        MvcResult result = mockMvc.perform(post(
                                "/api/v1/projects/{projectId}/workflows/{key}/runs", bootstrap.projectId(), key)
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsByteArray())
                .get("id").stringValue());
    }

    private JsonNode getRun(Bootstrap bootstrap, UUID runId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/v1/workflow-runs/{id}", runId)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    private void poll(UUID runId) throws InterruptedException {
        PostgresWorkflowWorker worker = new PostgresWorkflowWorker(
                dao, preparation, executors, completion, leaseRenewal, 120);
        for (int attempt = 0; attempt < 100; attempt++) {
            var ids = jdbcTemplate.queryForList(
                    "SELECT id FROM step_runs WHERE workflow_run_id = ? AND status = 'QUEUED' ORDER BY created_at",
                    UUID.class, runId);
            if (!ids.isEmpty() && worker.processStep(ids.getFirst(), runId)) return;
            Thread.sleep(10);
        }
        throw new AssertionError("Worker did not claim expected step");
    }

    private void respond(HttpExchange exchange) throws IOException {
        calls.incrementAndGet();
        byte[] body = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private record Bootstrap(UUID projectId, String apiKey) {}
}
