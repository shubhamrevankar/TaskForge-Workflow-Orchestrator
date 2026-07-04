package com.taskforge.recovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskforge.TestcontainersConfiguration;
import com.taskforge.execution.PreparedStep;
import com.taskforge.execution.StepCompletionService;
import com.taskforge.execution.StepExecutionPreparationService;
import com.taskforge.execution.StepExecutionResult;
import com.taskforge.outbox.OutboxRepository;
import com.taskforge.scheduler.LeaseRecoveryService;
import com.taskforge.scheduler.QueuedStepReconciliationService;
import com.taskforge.workers.StepRunDao;
import com.taskforge.workers.WorkerRecord;
import com.taskforge.workers.WorkerRegistryService;
import com.taskforge.workflows.domain.StepRun;
import com.taskforge.workflows.domain.enums.StepRunStatus;
import com.taskforge.workflows.domain.enums.WorkflowRunStatus;
import com.taskforge.workflows.repository.StepRunRepository;
import com.taskforge.workflows.repository.WorkflowRunRepository;
import java.time.Duration;
import java.util.UUID;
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
class CrashRecoveryIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private StepRunDao dao;
    @Autowired private StepExecutionPreparationService preparation;
    @Autowired private StepCompletionService completion;
    @Autowired private LeaseRecoveryService recovery;
    @Autowired private QueuedStepReconciliationService reconciliation;
    @Autowired private StepRunRepository stepRepository;
    @Autowired private WorkflowRunRepository runRepository;
    @Autowired private OutboxRepository outboxRepository;
    @Autowired private WorkerRegistryService workerRegistry;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void fencesLateWorkerRecoversLeaseAndDeadLettersAfterCrashBudget() throws Exception {
        RunIds ids = createQueuedRun();
        StepRunDao.Lease firstLease = dao.tryLeaseStep(
                ids.stepRunId(), ids.runId(), "crashed-worker", Duration.ofSeconds(120)).orElseThrow();
        PreparedStep staleAttempt = preparation.prepare(ids.stepRunId(), firstLease.leaseToken()).orElseThrow();
        jdbcTemplate.update("UPDATE step_runs SET lease_expires_at = now() - interval '1 second' WHERE id = ?",
                ids.stepRunId());

        assertThat(recovery.recoverExpired()).isEqualTo(1);
        StepRun recovered = stepRepository.findById(ids.stepRunId()).orElseThrow();
        assertThat(recovered.getStatus()).isEqualTo(StepRunStatus.QUEUED);
        assertThat(recovered.getAttemptCount()).isEqualTo(1);
        assertThat(completion.complete(staleAttempt,
                StepExecutionResult.success(objectMapper.createObjectNode()))).isFalse();

        outboxRepository.deleteAll();
        assertThat(reconciliation.reconcile()).isEqualTo(1);
        assertThat(reconciliation.reconcile()).isZero();

        StepRunDao.Lease secondLease = dao.tryLeaseStep(
                ids.stepRunId(), ids.runId(), "second-worker", Duration.ofSeconds(120)).orElseThrow();
        assertThat(dao.renewLease(ids.stepRunId(), secondLease.leaseToken(),
                "second-worker", Duration.ofSeconds(120))).isTrue();
        jdbcTemplate.update("UPDATE step_runs SET lease_expires_at = now() - interval '1 second' WHERE id = ?",
                ids.stepRunId());
        assertThat(recovery.recoverExpired()).isEqualTo(1);
        assertThat(stepRepository.findById(ids.stepRunId()).orElseThrow().getStatus())
                .isEqualTo(StepRunStatus.DEAD_LETTERED);
        assertThat(runRepository.findById(ids.runId()).orElseThrow().getStatus())
                .isEqualTo(WorkflowRunStatus.FAILED);

        workerRegistry.heartbeat("second-worker", null);
        WorkerRecord worker = workerRegistry.list().stream()
                .filter(candidate -> candidate.getWorkerName().equals("second-worker"))
                .findFirst().orElseThrow();
        assertThat(worker.getStatus()).isEqualTo("ACTIVE");
        assertThat(worker.getCurrentStepRunId()).isNull();
    }

    private RunIds createQueuedRun() throws Exception {
        String projectKey = "recovery_" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult projectResult = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Recovery\",\"key\":\"" + projectKey + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode project = objectMapper.readTree(projectResult.getResponse().getContentAsByteArray());
        UUID projectId = UUID.fromString(project.get("id").stringValue());
        String apiKey = project.get("apiKey").stringValue();
        String definition = """
                {"key":"recover","name":"Recover","startStep":"work","steps":[
                {"key":"work","name":"Work","type":"HTTP","nextStep":null,
                "config":{"method":"POST","url":"http://127.0.0.1:65534/work"},
                "retryPolicy":{"maxAttempts":2,"backoffType":"FIXED","initialDelaySeconds":0,"maxDelaySeconds":0},
                "timeoutSeconds":10}]}
                """;
        mockMvc.perform(post("/api/v1/projects/{projectId}/workflows", projectId)
                        .header("Authorization", "Bearer " + apiKey)
                        .contentType(MediaType.APPLICATION_JSON).content(definition))
                .andExpect(status().isCreated());
        MvcResult runResult = mockMvc.perform(post(
                                "/api/v1/projects/{projectId}/workflows/recover/runs", projectId)
                        .header("Authorization", "Bearer " + apiKey)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode run = objectMapper.readTree(runResult.getResponse().getContentAsByteArray());
        return new RunIds(UUID.fromString(run.get("id").stringValue()),
                UUID.fromString(run.get("steps").get(0).get("id").stringValue()));
    }

    private record RunIds(UUID runId, UUID stepRunId) {}
}
