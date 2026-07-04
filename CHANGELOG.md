# Changelog

All notable changes are documented here. The project follows semantic versioning.

## [2.0.0] - 2026-07-04

### Added

- Immutable DAG edges, acyclic graph validation, race-safe parallel fork, and `ALL_SUCCESS` joins
- Timezone-aware cron schedules with durable occurrence idempotency and multi-instance claiming
- Production-oriented Helm chart with separate API/workers, probes, autoscaling, disruption budgets, and network policy
- Accessible visual DAG editor with JSON import/export and unknown-field preservation
- Organization ownership, quota records, append-only usage ledger, and invoice previews
- Optional OIDC JWT authentication, persistent memberships/security audit schema, and named RBAC permissions
- Durable inbound-message deduplication, external-operation evidence records, and a formal delivery guarantee matrix

### Compatibility

- v1 linear definitions are migrated to equivalent edge rows and remain executable/readable.
- Existing project API keys remain valid and receive the compatible project permission set.
- Database migrations V6–V10 are additive; use the documented backup/roll-forward procedure.

### Limitations

- Join policy is `ALL_SUCCESS`; conditional/partial joins are not silently inferred.
- OIDC deployment requires issuer/audience policy and identity-provider PKCE configuration.
- Billing is an auditable usage/invoice-preview foundation; no payment-card processing is included.
- External effects remain at least once unless the target cooperates with stable operation keys.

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
