CREATE TABLE dead_letter_steps (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id),
    workflow_run_id UUID NOT NULL REFERENCES workflow_runs(id),
    step_run_id UUID NOT NULL REFERENCES step_runs(id),
    reason TEXT NOT NULL,
    last_error TEXT,
    replayed BOOLEAN NOT NULL DEFAULT false,
    replay_step_run_id UUID REFERENCES step_runs(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    replayed_at TIMESTAMPTZ,
    CONSTRAINT uq_dead_letter_step UNIQUE (step_run_id)
);

CREATE INDEX idx_dead_letter_project_created ON dead_letter_steps(project_id, created_at DESC);
CREATE INDEX idx_dead_letter_unreplayed ON dead_letter_steps(project_id, replayed, created_at DESC);
