package com.taskforge.workflows.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.assertj.core.api.Assertions.assertThat;

import com.taskforge.TestcontainersConfiguration;
import java.util.UUID;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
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
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import com.taskforge.workflows.service.WorkflowExecutionService;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureMetrics
class WorkflowDefinitionApiIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private WorkflowExecutionService executionService;

    @Test
    void createsProjectAuthenticatesAndPersistsWorkflowAtomically() throws Exception {
        Bootstrap first = createProject("project_" + UUID.randomUUID().toString().substring(0, 8));

        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", first.projectId())
                        .header("Authorization", "Bearer " + first.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validWorkflowJson("orders")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value("orders"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/projects/{projectId}/workflows/orders", first.projectId())
                        .header("Authorization", "Bearer " + first.apiKey()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.definition.startStep").value("validate"))
                .andExpect(jsonPath("$.definition.steps.length()").value(2));

        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", first.projectId())
                        .header("Authorization", "Bearer " + first.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validWorkflowJson("orders")))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsInvalidWorkflowAndCrossProjectAccess() throws Exception {
        Bootstrap first = createProject("first_" + UUID.randomUUID().toString().substring(0, 8));
        Bootstrap second = createProject("second_" + UUID.randomUUID().toString().substring(0, 8));

        String cyclic = validWorkflowJson("cyclic").replace("\"nextStep\":null", "\"nextStep\":\"validate\"");
        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", first.projectId())
                        .header("Authorization", "Bearer " + first.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cyclic))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/projects/{projectId}/workflows", second.projectId())
                        .header("Authorization", "Bearer " + first.apiKey()))
                .andExpect(status().isNotFound());
    }

    @Test
    void storesOnlyApiKeyHashAndHonorsRevocation() throws Exception {
        Bootstrap bootstrap = createProject("keys_" + UUID.randomUUID().toString().substring(0, 8));
        String storedHash = jdbcTemplate.queryForObject(
                "SELECT key_hash FROM api_keys WHERE project_id = ?", String.class, bootstrap.projectId());
        assertThat(storedHash).hasSize(64).doesNotContain(bootstrap.apiKey());

        MvcResult issuedResult = mockMvc.perform(post("/api/v1/projects/{projectId}/api-keys", bootstrap.projectId())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Automation\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apiKey").isNotEmpty())
                .andReturn();
        JsonNode issued = objectMapper.readTree(issuedResult.getResponse().getContentAsByteArray());
        String issuedKey = issued.get("apiKey").stringValue();
        String issuedId = issued.get("id").stringValue();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                                "/api/v1/projects/{projectId}/api-keys/{keyId}", bootstrap.projectId(), issuedId)
                        .header("Authorization", "Bearer " + bootstrap.apiKey()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/projects/{projectId}/workflows", bootstrap.projectId())
                        .header("Authorization", "Bearer " + issuedKey))
                .andExpect(status().isForbidden());
    }

    @Test
    void triggersOneDurableRunForConcurrentIdempotentRequests() throws Exception {
        Bootstrap bootstrap = createProject("runs_" + UUID.randomUUID().toString().substring(0, 8));
        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", bootstrap.projectId())
                        .header("Authorization", "Bearer " + bootstrap.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validWorkflowJson("orders")))
                .andExpect(status().isCreated());

        JsonNode input = objectMapper.readTree("{\"orderId\":\"ORD-1001\"}");
        try (var executor = Executors.newFixedThreadPool(6)) {
            List<Callable<UUID>> calls = java.util.stream.IntStream.range(0, 12)
                    .mapToObj(index -> (Callable<UUID>) () -> executionService
                            .trigger(bootstrap.projectId(), "orders", "order-1001", input)
                            .getId())
                    .toList();
            Set<UUID> ids = executor.invokeAll(calls).stream()
                    .map(future -> {
                        try { return future.get(); }
                        catch (Exception exception) { throw new AssertionError(exception); }
                    })
                    .collect(java.util.stream.Collectors.toSet());
            assertThat(ids).hasSize(1);
            UUID runId = ids.iterator().next();

            mockMvc.perform(get("/api/v1/workflow-runs/{runId}", runId)
                            .header("Authorization", "Bearer " + bootstrap.apiKey()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("RUNNING"))
                    .andExpect(jsonPath("$.steps.length()").value(1))
                    .andExpect(jsonPath("$.steps[0].status").value("QUEUED"));
            mockMvc.perform(get("/api/v1/workflow-runs/{runId}/events", runId)
                            .header("Authorization", "Bearer " + bootstrap.apiKey()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].eventType").value("WORKFLOW_STARTED"))
                    .andExpect(jsonPath("$[1].eventType").value("STEP_QUEUED"));

            Integer runCount = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM workflow_runs WHERE project_id = ? AND idempotency_key = ?",
                    Integer.class, bootstrap.projectId(), "order-1001");
            assertThat(runCount).isEqualTo(1);
            Integer outboxCount = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM outbox_messages WHERE payload_json ->> 'workflowRunId' = ?",
                    Integer.class, runId.toString());
            assertThat(outboxCount).isEqualTo(1);
            mockMvc.perform(get("/api/v1/projects/{projectId}/dashboard/metrics", bootstrap.projectId())
                            .header("Authorization", "Bearer " + bootstrap.apiKey()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeWorkflows").value(1));
        }
    }

    @Test
    void allowsConfiguredDashboardOriginPreflight() throws Exception {
        mockMvc.perform(options("/api/v1/projects")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("taskforge_workflow_runs_active")));
    }

    private Bootstrap createProject(String key) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Integration project\",\"key\":\"" + key + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apiKey").isNotEmpty())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsByteArray());
        return new Bootstrap(UUID.fromString(body.get("id").stringValue()), body.get("apiKey").stringValue());
    }

    private String validWorkflowJson(String key) {
        return """
                {
                  "key":"%s","name":"Orders","startStep":"validate",
                  "steps":[
                    {"key":"validate","name":"Validate","type":"HTTP","nextStep":"finish",
                     "config":{"method":"POST","url":"https://example.com/validate"},
                     "retryPolicy":{"maxAttempts":3,"backoffType":"EXPONENTIAL","initialDelaySeconds":1,"maxDelaySeconds":10},
                     "timeoutSeconds":30},
                    {"key":"finish","name":"Finish","type":"HTTP","nextStep":null,
                     "config":{"method":"POST","url":"https://example.com/finish"},
                     "retryPolicy":{"maxAttempts":1,"backoffType":"FIXED","initialDelaySeconds":0,"maxDelaySeconds":0},
                     "timeoutSeconds":30}
                  ]
                }
                """.formatted(key);
    }

    private record Bootstrap(UUID projectId, String apiKey) {}
}
