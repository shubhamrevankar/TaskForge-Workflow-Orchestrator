CREATE TABLE organizations (id UUID PRIMARY KEY, name VARCHAR(160) NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now());
INSERT INTO organizations(id,name) VALUES ('00000000-0000-0000-0000-000000000001','Legacy organization');
ALTER TABLE projects ADD COLUMN organization_id UUID REFERENCES organizations(id);
UPDATE projects SET organization_id='00000000-0000-0000-0000-000000000001';
ALTER TABLE projects ALTER COLUMN organization_id SET NOT NULL;
ALTER TABLE projects ALTER COLUMN organization_id SET DEFAULT '00000000-0000-0000-0000-000000000001';
CREATE INDEX idx_projects_organization ON projects(organization_id);

CREATE TABLE organization_quotas (
 organization_id UUID PRIMARY KEY REFERENCES organizations(id), max_definitions INTEGER NOT NULL DEFAULT 1000,
 max_active_runs INTEGER NOT NULL DEFAULT 10000, max_monthly_runs BIGINT NOT NULL DEFAULT 1000000,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now());
INSERT INTO organization_quotas(organization_id) SELECT id FROM organizations;

CREATE TABLE usage_ledger (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id), project_id UUID NOT NULL REFERENCES projects(id),
 event_type VARCHAR(50) NOT NULL, units BIGINT NOT NULL CHECK(units>0), source_id UUID NOT NULL,
 occurred_at TIMESTAMPTZ NOT NULL DEFAULT now(), CONSTRAINT uq_usage_source UNIQUE(event_type,source_id));
CREATE INDEX idx_usage_ledger_org_time ON usage_ledger(organization_id,occurred_at);

CREATE FUNCTION record_workflow_run_usage() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 INSERT INTO usage_ledger(id,organization_id,project_id,event_type,units,source_id,occurred_at)
 SELECT gen_random_uuid(),p.organization_id,NEW.project_id,'WORKFLOW_RUN',1,NEW.id,NEW.created_at FROM projects p WHERE p.id=NEW.project_id
 ON CONFLICT(event_type,source_id) DO NOTHING;
 RETURN NEW;
END $$;
CREATE TRIGGER workflow_run_usage AFTER INSERT ON workflow_runs FOR EACH ROW EXECUTE FUNCTION record_workflow_run_usage();
