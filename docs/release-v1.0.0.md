# TaskForge v1.0.0 release evidence

Release date: 2026-07-04

## Acceptance mapping

| Capability | Evidence |
|---|---|
| project creation, key auth, isolation | authenticated API integration tests; browser create/connect journey |
| definition validation and immutable versions | validator unit tests, migration tests, definition API integration tests |
| idempotent/concurrent trigger | database uniqueness plus API integration concurrency coverage |
| HTTP sequential execution | `SequentialExecutionIntegrationTest` against PostgreSQL |
| delay and approval | `DelayApprovalIntegrationTest` |
| fixed/exponential retry and cap | `RetryPolicyServiceTest`, `RetryPolicyTest`, retry integration test |
| dead letter and replay | `RetryDeadLetterIntegrationTest` and deterministic demo |
| Redis outbox delivery | `OutboxRedisIntegrationTest` |
| consumer groups, lease, fencing | `RedisWorkerIntegrationTest` and recovery integration test |
| heartbeat and expired-lease recovery | `CrashRecoveryIntegrationTest` |
| metrics/readiness | API integration assertions and Prometheus configuration validation |
| dashboard | Vitest component/client tests, production build, live Chromium control-plane journey |
| migrations | clean Testcontainers PostgreSQL Flyway migration test |

## Reproducible commands

```bash
make check
docker compose --profile observability config --quiet
cd frontend && npm audit --registry=https://registry.npmjs.org --audit-level=high
cd frontend && npx playwright test --list
```

The CI release gate additionally builds every image, starts Compose from empty volumes, runs Chromium E2E, performs dependency/filesystem scans, and uploads failure evidence. Load-test measurements are generated only by [the documented k6 procedure](testing.md#load-suite); no synthetic number is reported.

## Release invariants

- PostgreSQL remains the source of truth.
- Queue delivery and remote execution are at least once.
- All queue-triggered state commits are conditional/fenced.
- Retry/delay/recovery state is durable.
- Historical workflow versions and events are immutable audit evidence.
- API credentials are never persisted in plaintext.

## Local environment note

On the release-authoring machine, all source, integration, dependency, configuration, live-browser, success, retry, and dead-letter/replay gates passed against fresh PostgreSQL/Redis state. Container image pulling from the configured corporate mirror was unavailable, so image-build and empty-volume Compose rehearsal are enforced by CI and are not represented as locally measured evidence. No k6 performance figures are claimed because that tool was not available on the release-authoring machine.
