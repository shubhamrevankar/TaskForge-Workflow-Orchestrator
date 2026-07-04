# HTTP API

The base URL is `http://localhost:8080/api/v1`. JSON is used throughout. Except for project bootstrap and health/metrics, send `Authorization: Bearer <api-key>`. Errors use a stable JSON envelope with an HTTP status, message, path, timestamp, and correlation ID.

## Projects and keys

`POST /projects` accepts `{"name":"Demo","key":"demo"}`. It returns a project plus a bootstrap `apiKey` exactly once. Project keys and workflow keys use lowercase letters, digits, and underscores.

Authenticated endpoints:

- `POST /projects/{projectId}/api-keys` — issue a key with `name` and optional ISO-8601 `expiresAt`
- `GET /projects/{projectId}/api-keys` — metadata only; hashes/plaintext are never returned
- `DELETE /projects/{projectId}/api-keys/{keyId}` — revoke

## Workflow definitions

`POST /projects/{projectId}/workflows` creates and activates version 1. A minimal HTTP definition is:

```json
{
  "key": "charge_order",
  "name": "Charge order",
  "description": "A deterministic example",
  "startStep": "charge",
  "steps": [{
    "key": "charge",
    "name": "Charge",
    "type": "HTTP",
    "nextStep": null,
    "config": {"method": "POST", "url": "http://mock-service:8081/payments/charge"},
    "retryPolicy": {"maxAttempts": 3, "backoffType": "EXPONENTIAL", "initialDelaySeconds": 1, "maxDelaySeconds": 30},
    "timeoutSeconds": 10
  }]
}
```

The server rejects missing targets, duplicate keys, cycles, unreachable nodes, invalid type configuration, and definitions over configured bounds. `GET /projects/{projectId}/workflows` lists definitions and `GET /projects/{projectId}/workflows/{workflowKey}` returns one with its active immutable version.

Step-specific configuration:

- `HTTP`: `method` and absolute `url`
- `DELAY`: `durationSeconds`
- `MANUAL_APPROVAL`: `approvalRole`

## Runs

`POST /projects/{projectId}/workflows/{workflowKey}/runs` accepts any JSON input. Send an `Idempotency-Key`; reusing it within the same workflow/project returns the original durable run instead of creating another.

- `GET /projects/{projectId}/workflow-runs?page=0&size=20`
- `GET /workflow-runs/{runId}`
- `GET /workflow-runs/{runId}/events`
- `POST /workflow-runs/{runId}/cancel`
- `POST /step-runs/{stepRunId}/approve` or `/reject`, with an optional `comment`

Approval is conditional: only the active approval step can be approved, and duplicate/racing decisions cannot advance it twice.

## Operations

- `GET /projects/{projectId}/workers`
- `GET /projects/{projectId}/dead-letter-steps`
- `POST /dead-letter-steps/{deadLetterId}/replay`
- `GET /projects/{projectId}/dashboard`
- `GET /actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/prometheus`

Pagination is zero-based and bounded. UUID resources are authorization-checked through their owning project. Use `X-Correlation-Id` to supply a traceable request identifier; TaskForge generates one when absent.
