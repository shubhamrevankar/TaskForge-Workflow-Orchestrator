package com.taskforge.scheduling;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;

@Entity @Table(name = "workflow_schedules")
public class WorkflowSchedule {
    @Id private UUID id;
    @Column(name="project_id", nullable=false) private UUID projectId;
    @Column(name="workflow_definition_id", nullable=false) private UUID workflowDefinitionId;
    @Column(name="workflow_key", nullable=false) private String workflowKey;
    @Column(name="cron_expression", nullable=false) private String cronExpression;
    @Column(nullable=false) private String timezone;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name="input_json", nullable=false, columnDefinition="jsonb") private JsonNode inputJson;
    @Column(nullable=false) private boolean enabled;
    @Column(name="misfire_policy", nullable=false) private String misfirePolicy;
    @Column(name="next_fire_at", nullable=false) private Instant nextFireAt;
    @Column(name="last_fire_at") private Instant lastFireAt;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="updated_at", nullable=false) private Instant updatedAt;
    protected WorkflowSchedule() {}
    static WorkflowSchedule create(UUID projectId, UUID definitionId, String workflowKey, String cron,
            String timezone, JsonNode input, String misfire, Instant next, Instant now) {
        var schedule = new WorkflowSchedule(); schedule.id=UUID.randomUUID(); schedule.projectId=projectId;
        schedule.workflowDefinitionId=definitionId; schedule.workflowKey=workflowKey; schedule.cronExpression=cron;
        schedule.timezone=timezone; schedule.inputJson=input; schedule.enabled=true; schedule.misfirePolicy=misfire;
        schedule.nextFireAt=next; schedule.createdAt=now; schedule.updatedAt=now; return schedule;
    }
    void fired(Instant occurrence, Instant next) { lastFireAt=occurrence; nextFireAt=next; updatedAt=Instant.now(); }
    void setEnabled(boolean value, Instant now) { enabled=value; updatedAt=now; }
    public UUID getId(){return id;} public UUID getProjectId(){return projectId;}
    public String getWorkflowKey(){return workflowKey;} public String getCronExpression(){return cronExpression;}
    public String getTimezone(){return timezone;} public JsonNode getInputJson(){return inputJson;}
    public boolean isEnabled(){return enabled;} public String getMisfirePolicy(){return misfirePolicy;}
    public Instant getNextFireAt(){return nextFireAt;} public Instant getLastFireAt(){return lastFireAt;}
}
