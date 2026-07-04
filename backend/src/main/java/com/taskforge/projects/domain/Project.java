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

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Project() {}

    private Project(UUID id, String name, String key, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.key = key;
        this.createdAt = createdAt;
    }

    public static Project create(String name, String key, Instant now) {
        return new Project(UUID.randomUUID(), name, key, now);
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getKey() { return key; }
    public Instant getCreatedAt() { return createdAt; }
}
