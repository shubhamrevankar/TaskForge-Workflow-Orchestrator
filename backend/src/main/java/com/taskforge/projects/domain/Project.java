package com.taskforge.projects.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "projects")
public class Project {
    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 80)
    private String key;
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Project() {}

    private Project(UUID id, UUID organizationId, String name, String key, Instant createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.name = name;
        this.key = key;
        this.createdAt = createdAt;
    }

    public static Project create(UUID organizationId, String name, String key, Instant now) {
        return new Project(UUID.randomUUID(), organizationId, name, key, now);
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getKey() { return key; }
    public UUID getOrganizationId() { return organizationId; }
    public Instant getCreatedAt() { return createdAt; }
}
