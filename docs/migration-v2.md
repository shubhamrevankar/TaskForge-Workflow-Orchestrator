# Migrating from TaskForge v1 to v2

Back up PostgreSQL and rehearse on a production-sized copy. Deploy migrations V6–V10 before enabling v2-only APIs. V6 backfills every linear `next_step_key` into an immutable edge, so old definitions and run history are unchanged. V8 assigns existing projects to a legacy organization; administrators should create/associate intended organizations before enabling billing reports. V9 adds memberships but keeps project API keys valid. Redis data requires no migration because it is delivery state, not truth.

Roll out API instances first with schedulers disabled, verify Flyway/readiness, then enable one scheduler instance and roll workers/frontends. Configure OIDC issuer/audience only after API-key regression passes. Render environment-specific Helm values and narrow egress policy. Monitor migration duration, unpublished outbox, leases, schedule lag, and DLQ.

Database migrations are forward-only. Rollback means restoring the backup or running v1 binaries against a pre-migration database; do not delete v2 tables after v2 definitions/runs exist. Export definitions and usage before disaster recovery. Stable trigger/API-key behavior and v1 endpoints remain compatible.
