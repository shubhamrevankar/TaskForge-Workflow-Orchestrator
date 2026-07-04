# Test strategy

The verification pyramid tests pure transition/validation logic, repository and scheduler races against real PostgreSQL/Redis, API authorization and idempotency, deterministic failure/recovery integration paths, UI components, and browser journeys.

| Risk | Primary evidence |
|---|---|
| invalid/cyclic definitions | validator unit/property-style cases and API integration tests |
| duplicate trigger/delivery | unique constraints and concurrent integration tests |
| transaction/queue gap | outbox + Redis integration tests |
| retry/DLQ errors | fake-policy unit tests and deterministic integration test |
| worker crash/stale commit | lease recovery/fencing integration test and recovery demo |
| delayed/approval progression | clock-aware integration tests |
| project data leakage | authenticated API isolation tests |
| dashboard regression | Vitest plus Playwright real-stack smoke |
| migration drift | Flyway clean-database CI job |

Run all local source checks with `make check`. `make e2e` expects the Compose stack and installed Playwright Chromium. CI stores Playwright traces/screenshots on failures.

## Load suite

Install k6, start the stack, run `make smoke`, then export the printed values:

```bash
K6_PROJECT_ID=... K6_API_KEY=... K6_WORKFLOW_KEY=... \
K6_TRIGGER_COUNT=1000 k6 run load/k6-trigger.js
```

The suite asserts API error rate and records trigger latency, idempotent retriggers, and terminal reconciliation. Record machine CPU/RAM, Docker resources, worker count, database/Redis versions, commit SHA, k6 summary, metrics snapshots, and unfinished runs in a dated report. Run twice and investigate material drift. No benchmark result is checked into release notes unless actually measured.

## Security checks

CI performs npm audit, Gradle dependency review on pull requests, Trivy filesystem/image scans, secret scanning, and container build validation. Findings must be fixed or documented with affected version, exploitability, owner, and review date. Generated bootstrap keys must never enter fixtures, logs, screenshots, or commits.
