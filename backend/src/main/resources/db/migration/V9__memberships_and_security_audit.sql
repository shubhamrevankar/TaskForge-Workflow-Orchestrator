CREATE TABLE organization_memberships (
 organization_id UUID NOT NULL REFERENCES organizations(id), subject VARCHAR(200) NOT NULL,
 role VARCHAR(30) NOT NULL CHECK(role IN ('VIEWER','OPERATOR','DEVELOPER','ADMIN','BILLING_ADMIN')),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), PRIMARY KEY(organization_id,subject));
CREATE TABLE security_audit_events (
 id UUID PRIMARY KEY, organization_id UUID REFERENCES organizations(id), subject VARCHAR(200) NOT NULL,
 action VARCHAR(100) NOT NULL, target_type VARCHAR(80), target_id VARCHAR(200), metadata_json JSONB,
 occurred_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE INDEX idx_security_audit_org_time ON security_audit_events(organization_id,occurred_at);
