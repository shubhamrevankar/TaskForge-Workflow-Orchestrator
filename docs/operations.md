# Operations guide

## Delivery and failure semantics

TaskForge provides durable at-least-once step execution. The transactional outbox prevents a committed step from being forgotten if Redis is down. Consumer groups and pending-message claiming make delivery recoverable. Database leases and fencing prevent two workers from both committing state, but cannot make an arbitrary remote HTTP side effect exactly once. HTTP requests therefore include a stable `Idempotency-Key` equal to the step-run ID; downstream services should persist and deduplicate it.

Retryable HTTP results are 5xx, 408, and 429 plus transport errors. Other 4xx results are permanent. Policies cap attempts and delay; exhausted steps enter the dead-letter view. Replay creates a fresh eligible attempt only after an operator has addressed the cause. Cancellation is cooperative and terminal for state progression; an already-sent remote request cannot be recalled.

## Configuration

Important environment variables include:

| Variable | Default | Purpose |
|---|---:|---|
| `TASKFORGE_DATABASE_URL` | local PostgreSQL | JDBC URL |
| `TASKFORGE_REDIS_HOST` / `TASKFORGE_REDIS_PORT` | localhost / 6379 | queue endpoint |
| `TASKFORGE_REDIS_WORKER_ENABLED` | false | run stream worker in this process |
| `TASKFORGE_OUTBOX_PUBLISHER_ENABLED` | false | run publisher |
| `TASKFORGE_RETRY_SCHEDULER_ENABLED` | false | release due retries/delays |
| `TASKFORGE_RECOVERY_SCHEDULER_ENABLED` | false | recover leases/reconcile queue |
| `TASKFORGE_EXECUTION_LEASE_SECONDS` | 120 | execution lease duration |
| `TASKFORGE_HTTP_MAX_RESPONSE_BYTES` | 1048576 | stored response cap |
| `TASKFORGE_ALLOWED_ORIGINS` | localhost:3000 | dashboard CORS origin |
| `TASKFORGE_RETENTION_CLEANUP_ENABLED` | false | enable safe cleanup |

The Compose API owns publishing/scheduling/recovery and the worker only consumes tasks. Scale workers with `docker compose up --scale worker=3`; do not publish worker ports when scaling (the provided fixed health port is for the default single worker).

## Health, metrics, and logs

Liveness reports process health without requiring dependencies. Readiness includes PostgreSQL and Redis. Prometheus exports bounded-label counters/timers for triggers, step outcomes, retries, recovery, queue/outbox depth, dead letters, and workers. Structured log lines carry `correlationId`; API keys and authorization headers must never be logged.

The optional `observability` profile provisions a TaskForge Grafana overview. Alert on growing unpublished outbox, stale workers, expired leases, dead-letter growth, and sustained failure/retry rates.

## Recovery playbook

1. Check readiness and dependency connectivity.
2. Inspect worker heartbeat, queue pending depth, unpublished outbox, and expired leases.
3. Restore PostgreSQL first, then Redis, then API/schedulers and workers.
4. Let publisher/reconciliation recover committed work; do not manually manufacture Redis messages.
5. Confirm stale lease fencing and event progression before replaying dead letters.
6. Replay only after the remote failure or configuration is repaired.

For an intentional exercise, run `make demo-recovery`. Redis can be restarted with `docker compose restart redis`; committed outbox rows remain in PostgreSQL.

## Retention and graceful shutdown

Cleanup is opt-in. It removes published outbox rows past the cutoff and stale operational records in bounded batches; active run/event audit data is retained. Before reducing retention, confirm compliance and debugging needs. During shutdown Spring stops accepting work and honors its graceful termination window; Kubernetes deployments must give workers longer than the HTTP timeout/lease budget.

## Troubleshooting

- **Run remains queued:** check API readiness, unpublished outbox, worker health, Redis group/pending entries, then reconciliation metrics.
- **Run remains running:** inspect lease expiry and worker heartbeat; recovery should requeue it after the lease.
- **Repeated remote effects:** verify the downstream service persists the stable idempotency key.
- **Dashboard unauthorized:** re-enter the matching project UUID/API key; credentials stay in browser memory and disappear on refresh.
- **Compose build timeout:** verify Docker Hub access/proxy/mirror settings; source-level Compose validation does not pull images.
- **Integration tests cannot find Docker:** set `DOCKER_HOST` to the active daemon socket; Rancher Desktop users may also need `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock` and disabled Ryuk locally.
