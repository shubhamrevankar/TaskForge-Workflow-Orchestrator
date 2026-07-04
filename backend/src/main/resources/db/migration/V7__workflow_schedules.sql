CREATE TABLE workflow_schedules (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id),
    workflow_definition_id UUID NOT NULL REFERENCES workflow_definitions(id),
    workflow_key VARCHAR(120) NOT NULL,
    cron_expression VARCHAR(120) NOT NULL,
    timezone VARCHAR(80) NOT NULL,
    input_json JSONB NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    misfire_policy VARCHAR(30) NOT NULL DEFAULT 'SKIP' CHECK (misfire_policy IN ('SKIP', 'FIRE_ONCE')),
    next_fire_at TIMESTAMPTZ NOT NULL,
    last_fire_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_workflow_schedules_due ON workflow_schedules(enabled, next_fire_at);
