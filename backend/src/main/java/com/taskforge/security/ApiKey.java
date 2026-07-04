package com.taskforge.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "api_keys")
public class ApiKey {
    @Id
    private UUID id;
    @Column(name = "project_id", nullable = false)
    private UUID projectId;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(name = "key_prefix", nullable = false, length = 24)
    private String keyPrefix;
    @Column(name = "key_hash", nullable = false, unique = true, length = 64)
    private String keyHash;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "expires_at")
    private Instant expiresAt;
    @Column(name = "revoked_at")
    private Instant revokedAt;
    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    protected ApiKey() {}

    private ApiKey(UUID id, UUID projectId, String name, String prefix, String hash, Instant now, Instant expiresAt) {
        this.id = id;
        this.projectId = projectId;
        this.name = name;
        this.keyPrefix = prefix;
        this.keyHash = hash;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    public static ApiKey create(UUID projectId, String name, String prefix, String hash, Instant now, Instant expiresAt) {
        return new ApiKey(UUID.randomUUID(), projectId, name, prefix, hash, now, expiresAt);
    }

    public boolean isActive(Instant now) {
        return revokedAt == null && (expiresAt == null || expiresAt.isAfter(now));
    }

    public void revoke(Instant now) { revokedAt = now; }
    public void markUsed(Instant now) { lastUsedAt = now; }
    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public String getName() { return name; }
    public String getKeyPrefix() { return keyPrefix; }
    public String getKeyHash() { return keyHash; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
}
