# TaskForge

TaskForge is a durable workflow orchestration platform. It accepts versioned workflow definitions, starts runs idempotently, executes HTTP, delay, and manual-approval steps, and preserves enough state to retry or recover work after process and queue failures.

TaskForge 2 supports validated DAGs, parallel `ALL_SUCCESS` joins, schedules, Kubernetes deployment, visual editing, organization usage accounting, and optional OIDC/RBAC. PostgreSQL remains the source of truth while Redis Streams is an at-least-once delivery accelerator.

## Features

- Immutable, versioned workflow definitions with validation
- Project-scoped hash-only API keys and idempotent run triggers
- HTTP, durable delay, and manual approval steps
- Fixed or exponential retries, dead-letter inspection, repair, and replay
- Transactional outbox, Redis consumer groups, leased execution, fencing, heartbeats, and crash recovery
- Cancellation, event timelines, worker health, operational metrics, and retention controls
- Next.js operations dashboard and deterministic external-service simulator
- Docker Compose development stack with optional Prometheus and Grafana

## Architecture

```mermaid
flowchart LR
  U[API client / dashboard] --> A[Spring Boot API]
  A -->|definitions, runs, events, outbox| P[(PostgreSQL)]
  A -->|publish committed outbox| R[(Redis Streams)]
  W[Worker] -->|consumer group| R
  W -->|lease, fence, transition| P
  W --> M[External HTTP service]
  S[Recovery / retry schedulers] --> P
  O[Prometheus / Grafana] --> A
```

PostgreSQL owns all durable state. A run transaction writes the first step and an outbox row atomically. The publisher sends that row to Redis; a worker must then acquire a database lease before it performs a side effect. Duplicate messages are expected. Conditional transitions, unique constraints, and lease fencing keep them from producing duplicate TaskForge state transitions. Downstream HTTP services must honor the supplied `Idempotency-Key` to protect their own side effects.

Detailed diagrams and invariants are in [architecture.md](docs/architecture.md); the initial tradeoffs are recorded in [ADR 0001](docs/adr/0001-foundational-architecture.md).

## Run lifecycle

```mermaid
stateDiagram-v2
  [*] --> QUEUED
  QUEUED --> RUNNING
  RUNNING --> WAITING: delay / approval / retry
  WAITING --> RUNNING
  RUNNING --> SUCCEEDED
  RUNNING --> FAILED: retries exhausted
  QUEUED --> CANCELLED
  RUNNING --> CANCELLED
  WAITING --> CANCELLED
```

Step runs progress through `QUEUED`, `RUNNING`, and a terminal state, or `RETRY_SCHEDULED`/`WAITING_APPROVAL` while durable work is pending. Every meaningful transition produces an ordered workflow event. See [failure semantics](docs/operations.md#delivery-and-failure-semantics).

## Stack

- Java 21, Spring Boot 4, Gradle, Flyway, JPA/JDBC
- PostgreSQL 16 and Redis 7 Streams
- Next.js 16, React 19, TypeScript, Vitest, Playwright
- Testcontainers, Docker Compose, Prometheus, Grafana, and k6

## Quick start

Prerequisites: Docker Engine with Compose v2, `curl`, and `jq`.

```bash
make up
make smoke
```

If Docker Hub is unreachable but the PostgreSQL/Redis development images are already cached, use the native launcher (Java 21 and Node 22 required):

```bash
make native-up
make native-demo
```

The native dashboard runs at <http://localhost:3100>. Stop it with `make native-down`.

Open the dashboard at <http://localhost:3000>. `make smoke` prints a project ID and the only plaintext copy of its bootstrap API key; enter both in the dashboard connection panel. To include monitoring, use `make observability`, then open Prometheus at <http://localhost:9090> or Grafana at <http://localhost:3001> (`admin` / `taskforge`).

```bash
make down       # retain PostgreSQL data
make reset      # remove local volumes and state
```

Configuration is environment-driven; defaults and variable names are documented in [operations.md](docs/operations.md). Never commit or log generated API keys.

## API example

Create a project (the bootstrap key is returned once):

```bash
PROJECT=$(curl -fsS -X POST http://localhost:8080/api/v1/projects \
  -H 'Content-Type: application/json' \
  -d '{"name":"Demo","key":"demo"}')
PROJECT_ID=$(jq -r .id <<<"$PROJECT")
API_KEY=$(jq -r .apiKey <<<"$PROJECT")
```

Then authenticate project-scoped calls with `Authorization: Bearer $API_KEY`. Complete endpoint examples and payloads are in [api.md](docs/api.md).

## Deterministic demonstrations

```bash
make demo-success
make demo-retry
make demo-dead-letter
make demo-recovery
```

Each script creates isolated data, configures the simulator explicitly, waits with a deadline, and asserts its expected events/state. The crash demo stops only the worker, waits for lease expiry, restarts it, and verifies recovery. See [demo.md](docs/demo.md).

## Development and verification

```bash
make check
make check-backend
make check-frontend
make check-mock
```

Backend integration tests require a working Docker daemon because they exercise real PostgreSQL and Redis containers. Browser E2E runs against the Compose stack with `make e2e`. The [test strategy](docs/testing.md) maps failure modes to suites; CI also validates migrations, builds images, audits dependencies, and uploads E2E artifacts.

The load suite lives in [load/k6-trigger.js](load/k6-trigger.js). It defaults to 1,000 triggers and reports measurements from the machine on which it runs; this repository does not claim unmeasured benchmark numbers.

## Operational constraints

- Delivery is at least once. HTTP consumers need idempotency support.
- DAGs have one root and currently support only the explicit `ALL_SUCCESS` join policy.
- API keys are bearer credentials; rotate and scope them per project.
- Inputs and outputs are stored for orchestration/debugging and must not contain secrets.
- Redis loss delays delivery but does not delete committed workflow state; reconciliation republishes missing work.
- Cleanup is disabled by default and intentionally excludes active workflow audit state.

See [operations.md](docs/operations.md) for recovery, troubleshooting, metrics, graceful shutdown, and retention.

## Repository guide

- [IDEA.md](IDEA.md) — product specification
- [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) — milestone plan and acceptance gates
- [docs/architecture.md](docs/architecture.md) — components, schema, state, and correctness invariants
- [docs/api.md](docs/api.md) — HTTP API reference and examples
- [docs/demo.md](docs/demo.md) — reproducible demos
- [docs/testing.md](docs/testing.md) — verification strategy
- [docs/delivery-guarantees.md](docs/delivery-guarantees.md) — exact database boundaries and at-least-once networking
- [docs/migration-v2.md](docs/migration-v2.md) — v1 compatibility and rollout
- [CONTRIBUTING.md](CONTRIBUTING.md) — development workflow
- [SECURITY.md](SECURITY.md) — vulnerability reporting and secret handling

## License

TaskForge is available under the [MIT License](LICENSE).
