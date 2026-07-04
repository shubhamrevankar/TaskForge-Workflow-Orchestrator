CREATE TABLE outbox_messages (
    id UUID PRIMARY KEY,
    message_type VARCHAR(80) NOT NULL,
    payload_version INTEGER NOT NULL DEFAULT 1,
    payload_json JSONB NOT NULL,
    status VARCHAR(40) NOT NULL CHECK (status IN ('PENDING', 'PROCESSING', 'PUBLISHED')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    locked_until TIMESTAMPTZ,
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_outbox_status_next_attempt
    ON outbox_messages(status, next_attempt_at, created_at);
CREATE INDEX idx_outbox_processing_lease
    ON outbox_messages(status, locked_until) WHERE status = 'PROCESSING';
