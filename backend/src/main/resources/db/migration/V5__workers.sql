CREATE TABLE workers (
    id UUID PRIMARY KEY,
    worker_name VARCHAR(120) NOT NULL UNIQUE,
    status VARCHAR(40) NOT NULL CHECK (status IN ('ACTIVE', 'STOPPED')),
    last_heartbeat_at TIMESTAMPTZ NOT NULL,
    current_step_run_id UUID REFERENCES step_runs(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_workers_heartbeat ON workers(status, last_heartbeat_at);
