# Reproducible demos

Start with `make up`. Scripts require `curl` and `jq`, create unique project/workflow keys, and fail on an assertion or deadline.

| Command | Expected evidence |
|---|---|
| `make demo-success` | HTTP step completes and run is `SUCCEEDED` |
| `make demo-retry` | deterministic failures produce retry events before success |
| `make demo-dead-letter` | attempts exhaust, DLQ is visible, simulator is repaired, replay completes |
| `make demo-recovery` | worker is killed during a slow call, lease expires, worker restart completes run |

`make smoke` is the shortest health and success-flow check. Every command prints its project ID, run ID, final state, and timeline so the same run can be opened in the dashboard.

The recovery demo temporarily recreates the `worker` service and takes at least the configured lease interval. It does not stop the API process, because the API owns recovery/reconciliation schedulers. Do not use these scripts against a shared or production installation.

To inspect evidence manually:

```bash
curl -fsS -H "Authorization: Bearer $API_KEY" \
  "http://localhost:8080/api/v1/workflow-runs/$RUN_ID/events" | jq
curl -fsS http://localhost:8080/actuator/prometheus | grep '^taskforge_'
```

Load testing is separate and nondestructive only when pointed at an isolated project. See [testing.md](testing.md).
