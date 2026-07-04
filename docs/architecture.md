# Architecture and correctness model

## Component responsibilities

```mermaid
sequenceDiagram
  participant C as Client
  participant A as API / schedulers
  participant P as PostgreSQL
  participant R as Redis Streams
  participant W as Worker
  participant H as HTTP target
  C->>A: Trigger + Idempotency-Key
  A->>P: Insert run, step, event, outbox (one transaction)
  A-->>C: Durable run
  A->>P: Claim outbox batch
  A->>R: XADD task
  A->>P: Mark outbox published
  W->>R: XREADGROUP
  W->>P: Conditional lease acquisition
  W->>H: Request + stable Idempotency-Key
  W->>P: Fenced completion + event + next outbox
  W->>R: XACK
```

The API validates and persists definitions/runs. The outbox publisher bridges committed database work to Redis. Workers consume messages but trust only current database state. Retry, recovery, and reconciliation schedulers use bounded, multi-instance-safe claims. The dashboard never owns orchestration state.

## Durable schema

```mermaid
erDiagram
  PROJECTS ||--o{ API_KEYS : owns
  PROJECTS ||--o{ WORKFLOW_DEFINITIONS : owns
  WORKFLOW_DEFINITIONS ||--o{ WORKFLOW_VERSIONS : versions
  WORKFLOW_VERSIONS ||--o{ STEP_DEFINITIONS : contains
  WORKFLOW_VERSIONS ||--o{ WORKFLOW_RUNS : instantiates
  WORKFLOW_RUNS ||--o{ STEP_RUNS : executes
  WORKFLOW_RUNS ||--o{ WORKFLOW_EVENTS : records
  STEP_RUNS ||--o{ OUTBOX_MESSAGES : dispatches
  STEP_RUNS ||--o| DEAD_LETTER_STEPS : exhausts
```

Flyway migrations are append-only. IDs are UUIDs, timestamps are UTC, workflow versions are immutable, and project IDs participate in authorization boundaries. Database uniqueness enforces project workflow keys, workflow version numbers, trigger idempotency keys, and non-duplicated durable scheduling.

## State and concurrency invariants

1. PostgreSQL is authoritative; a Redis message is a hint to inspect and claim durable state.
2. Trigger creation and the initial outbox entry commit atomically.
3. A step side effect is attempted only after a conditional lease moves eligible state to `RUNNING`.
4. Lease owner/token checks fence a stale worker from committing after recovery.
5. Completion, the next step, its event, and its outbox record commit together.
6. Queue acknowledgement occurs only after the database transaction succeeds.
7. Retrying is a durable timestamped state, not an in-memory timer.
8. Idempotency protects TaskForge run creation; stable downstream keys must protect external side effects.

These give durable at-least-once execution, not magical exactly-once networking. A process can fail after the external service commits but before TaskForge records success. The repeat call therefore carries the same step-run key.

## Failure boundaries

| Failure | Durable response |
|---|---|
| API dies during trigger | transaction commits wholly or rolls back |
| publisher dies after `XADD` | duplicate delivery is harmless; DB claim gates execution |
| worker dies before lease | message remains pending/claimable |
| worker dies during HTTP | lease expires; recovery requeues with fencing |
| Redis unavailable | outbox remains unpublished; publisher/reconciliation retries |
| HTTP 5xx/408/429 | policy schedules fixed/exponential retry |
| permanent 4xx | step fails without retry |
| attempts exhausted | durable dead-letter record and failed run |

## v1 boundaries and evolution

v1 accepts a validated linear `nextStep` chain with one start and one terminal. This keeps readiness, cancellation, and output propagation explicit. Post-v1 migrations add graph edges without rewriting historical versions; every roadmap milestone begins with an ADR and backward-compatibility tests.
