package com.taskforge.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;

@Entity
@Table(name = "outbox_messages")
public class OutboxMessage {
    @Id private UUID id;
    @Column(name = "message_type", nullable = false) private String messageType;
    @Column(name = "payload_version", nullable = false) private int payloadVersion;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "payload_json", nullable = false, columnDefinition = "jsonb")
    private JsonNode payloadJson;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private OutboxStatus status;
    @Column(nullable = false) private int attempts;
    @Column(name = "next_attempt_at", nullable = false) private Instant nextAttemptAt;
    @Column(name = "locked_until") private Instant lockedUntil;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected OutboxMessage() {}

    public static OutboxMessage pending(String type, JsonNode payload, Instant now) {
        OutboxMessage message = new OutboxMessage();
        message.id = UUID.randomUUID();
        message.messageType = type;
        message.payloadVersion = 1;
        message.payloadJson = payload;
        message.status = OutboxStatus.PENDING;
        message.nextAttemptAt = now;
        message.createdAt = now;
        message.updatedAt = now;
        return message;
    }

    public void claim(Instant now, Instant lockedUntil) {
        status = OutboxStatus.PROCESSING;
        attempts++;
        this.lockedUntil = lockedUntil;
        updatedAt = now;
    }

    public void markPublished(Instant now) {
        status = OutboxStatus.PUBLISHED;
        publishedAt = now;
        lockedUntil = null;
        updatedAt = now;
    }

    public void reschedule(Instant now, Instant nextAttemptAt) {
        status = OutboxStatus.PENDING;
        lockedUntil = null;
        this.nextAttemptAt = nextAttemptAt;
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getMessageType() { return messageType; }
    public int getPayloadVersion() { return payloadVersion; }
    public JsonNode getPayloadJson() { return payloadJson; }
    public OutboxStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
}
