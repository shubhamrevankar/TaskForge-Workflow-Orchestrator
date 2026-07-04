package com.taskforge.workflows.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workflow_definitions")
public class WorkflowDefinition {
    @Id private UUID id;
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(nullable = false, length = 120) private String key;
    @Column(nullable = false, length = 200) private String name;
    @Column private String description;
    @Column(name = "latest_version", nullable = false) private int latestVersion;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected WorkflowDefinition() {}

    private WorkflowDefinition(UUID id, UUID projectId, String key, String name, String description, Instant now) {
        this.id = id;
        this.projectId = projectId;
        this.key = key;
        this.name = name;
        this.description = description;
        this.latestVersion = 1;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static WorkflowDefinition create(UUID projectId, String key, String name, String description, Instant now) {
        return new WorkflowDefinition(UUID.randomUUID(), projectId, key, name, description, now);
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public String getKey() { return key; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getLatestVersion() { return latestVersion; }
    public Instant getCreatedAt() { return createdAt; }
}
