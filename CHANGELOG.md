# Changelog

All notable changes are documented here. The project follows semantic versioning.

## [1.0.0] - 2026-07-04

### Added

- Project-scoped API-key authentication with hash-only storage and revocation
- Immutable, validated linear workflow definitions and idempotent triggers
- Durable HTTP, delay, and manual-approval execution with event timelines
- Transactional outbox and Redis Streams consumer-group delivery
- Database leases, fencing, worker heartbeats, retry scheduling, dead-letter replay, and crash recovery
- Workflow cancellation and operations APIs for runs, workers, metrics, and dead letters
- Next.js dashboard for authoring and operational control
- Deterministic mock HTTP service, Docker Compose stack, Prometheus/Grafana assets, demos, k6 suite, and CI

### Security and operations

- Bounded response storage, forbidden embedded secret fields, correlation IDs, readiness/liveness probes, graceful shutdown, and opt-in retention cleanup
- Real PostgreSQL/Redis integration coverage for durable state and failure paths

### Known limitations

- v1 workflow topology is a single validated linear chain; DAG/fork-join support is post-v1.
- Delivery is at least once. Remote services must deduplicate the stable HTTP `Idempotency-Key`.
- Authentication is project API-key based; browser OIDC and user RBAC are post-v1.
- Scheduled cron triggers, Kubernetes packaging, a visual graph editor, and tenant billing are post-v1.
- Workflow payloads are operational data, not a secret vault; do not put credentials in inputs or outputs.
- Benchmark results are intentionally omitted until measured on a documented machine/configuration.
