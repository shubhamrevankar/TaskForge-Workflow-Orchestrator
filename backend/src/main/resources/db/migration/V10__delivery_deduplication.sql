CREATE TABLE inbound_messages (
 id UUID PRIMARY KEY, project_id UUID NOT NULL REFERENCES projects(id), source VARCHAR(100) NOT NULL,
 message_id VARCHAR(200) NOT NULL, payload_json JSONB NOT NULL, received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT uq_inbound_message UNIQUE(project_id,source,message_id));
CREATE INDEX idx_inbound_received ON inbound_messages(received_at);
CREATE TABLE external_operations (
 operation_key UUID PRIMARY KEY, project_id UUID NOT NULL REFERENCES projects(id), step_run_id UUID REFERENCES step_runs(id),
 state VARCHAR(30) NOT NULL CHECK(state IN ('PENDING','CONFIRMED','AMBIGUOUS','REJECTED')),
 completion_token UUID NOT NULL, evidence_json JSONB, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE INDEX idx_external_operations_state ON external_operations(project_id,state,updated_at);
