CREATE TABLE workflow_edges (
    id UUID PRIMARY KEY,
    workflow_version_id UUID NOT NULL REFERENCES workflow_versions(id),
    source_step_key VARCHAR(120) NOT NULL,
    target_step_key VARCHAR(120) NOT NULL,
    condition_type VARCHAR(40) NOT NULL DEFAULT 'ALL_SUCCESS'
        CHECK (condition_type IN ('ALL_SUCCESS')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_workflow_edge UNIQUE (workflow_version_id, source_step_key, target_step_key),
    CONSTRAINT ck_workflow_edge_not_self CHECK (source_step_key <> target_step_key)
);

CREATE INDEX idx_workflow_edges_source ON workflow_edges(workflow_version_id, source_step_key);
CREATE INDEX idx_workflow_edges_target ON workflow_edges(workflow_version_id, target_step_key);

INSERT INTO workflow_edges(id, workflow_version_id, source_step_key, target_step_key, created_at)
SELECT gen_random_uuid(), workflow_version_id, step_key, next_step_key, created_at
FROM workflow_step_definitions
WHERE next_step_key IS NOT NULL;

CREATE UNIQUE INDEX uq_active_step_run_node
    ON step_runs(workflow_run_id, step_definition_id)
    WHERE status IN ('PENDING', 'QUEUED', 'RUNNING', 'RETRY_SCHEDULED', 'WAITING_FOR_APPROVAL', 'SUCCEEDED');
