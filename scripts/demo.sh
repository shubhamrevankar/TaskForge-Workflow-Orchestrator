#!/bin/sh
set -eu

MODE=${1:-success}
API_URL=${TASKFORGE_API_URL:-http://localhost:8080/api/v1}
MOCK_URL=${TASKFORGE_MOCK_URL:-http://localhost:8081}
MOCK_EXECUTION_URL=${TASKFORGE_WORKFLOW_MOCK_URL:-http://mock-service:8081}
TIMEOUT_SECONDS=${TASKFORGE_DEMO_TIMEOUT_SECONDS:-180}
STAMP=$(date +%s)-$$
PROJECT_KEY="demo_${MODE}_${STAMP}";
PROJECT_KEY=$(printf '%s' "$PROJECT_KEY" | tr '-' '_')

require() { command -v "$1" >/dev/null 2>&1 || { echo "Missing required command: $1" >&2; exit 1; }; }
require curl
require jq

api() {
  method=$1; path=$2; data=${3-}
  if [ -n "$data" ]; then
    curl -fsS -X "$method" "$API_URL$path" -H "Authorization: Bearer $API_KEY" -H 'Content-Type: application/json' -d "$data"
  else
    curl -fsS -X "$method" "$API_URL$path" -H "Authorization: Bearer $API_KEY"
  fi
}

wait_for_api() {
  end=$(( $(date +%s) + TIMEOUT_SECONDS ))
  until curl -fsS "${API_URL%/api/v1}/actuator/health/readiness" | jq -e '.status == "UP"' >/dev/null 2>&1; do
    [ "$(date +%s)" -lt "$end" ] || { echo 'API readiness deadline exceeded' >&2; exit 1; }
    sleep 2
  done
}

wait_for_status() {
  expected=$1
  end=$(( $(date +%s) + TIMEOUT_SECONDS ))
  while :; do
    RUN=$(api GET "/workflow-runs/$RUN_ID")
    status=$(printf '%s' "$RUN" | jq -r .status)
    [ "$status" = "$expected" ] && return
    case "$status" in FAILED|CANCELLED|SUCCEEDED|TIMED_OUT) echo "Unexpected terminal state: $status (wanted $expected)" >&2; events; exit 1;; esac
    [ "$(date +%s)" -lt "$end" ] || { echo "Timed out waiting for $expected; current=$status" >&2; events; exit 1; }
    sleep 1
  done
}

events() { api GET "/workflow-runs/$RUN_ID/events" | jq .; }

configure_mock() {
  endpoint=$1; mode=$2; failures=$3; delay=$4
  curl -fsS -X PUT "$MOCK_URL/control/scenarios/$endpoint" -H 'Content-Type: application/json' \
    -d "{\"mode\":\"$mode\",\"failures\":$failures,\"delayMs\":$delay,\"responseBytes\":0}" >/dev/null
}

create_workflow() {
  max_attempts=$1
  workflow_key="flow_${STAMP}"; workflow_key=$(printf '%s' "$workflow_key" | tr '-' '_')
  body=$(jq -n --arg key "$workflow_key" --arg url "$MOCK_EXECUTION_URL/payments/charge" --argjson attempts "$max_attempts" '
    {key:$key,name:"Demo workflow",description:"Generated deterministic demo",startStep:"charge",steps:[
      {key:"charge",name:"Charge",type:"HTTP",nextStep:null,config:{method:"POST",url:$url},
       retryPolicy:{maxAttempts:$attempts,backoffType:"FIXED",initialDelaySeconds:1,maxDelaySeconds:1},timeoutSeconds:30}]}' )
  api POST "/projects/$PROJECT_ID/workflows" "$body" >/dev/null
  # Trigger explicitly because this request also needs an idempotency header.
  RUN=$(curl -fsS -X POST "$API_URL/projects/$PROJECT_ID/workflows/$workflow_key/runs" \
    -H "Authorization: Bearer $API_KEY" -H 'Content-Type: application/json' \
    -H "Idempotency-Key: demo-$STAMP" -d "{\"demo\":\"$MODE\"}")
  RUN_ID=$(printf '%s' "$RUN" | jq -r .id)
}

wait_for_api
curl -fsS -X DELETE "$MOCK_URL/control/scenarios" >/dev/null
PROJECT=$(curl -fsS -X POST "$API_URL/projects" -H 'Content-Type: application/json' \
  -d "{\"name\":\"TaskForge $MODE demo\",\"key\":\"$PROJECT_KEY\"}")
PROJECT_ID=$(printf '%s' "$PROJECT" | jq -r .id)
API_KEY=$(printf '%s' "$PROJECT" | jq -r .apiKey)

case "$MODE" in
  success)
    configure_mock payments.charge SUCCESS 0 0
    create_workflow 3
    wait_for_status SUCCEEDED
    ;;
  retry)
    configure_mock payments.charge FAIL_N_THEN_SUCCEED 2 0
    create_workflow 4
    wait_for_status SUCCEEDED
    events | jq -e 'map(select(.eventType | contains("RETRY"))) | length >= 1' >/dev/null
    ;;
  dead-letter)
    configure_mock payments.charge ALWAYS_FAIL 0 0
    create_workflow 2
    wait_for_status FAILED
    DEAD=$(api GET "/projects/$PROJECT_ID/dead-letter-steps")
    DEAD_ID=$(printf '%s' "$DEAD" | jq -er '.[0].id')
    configure_mock payments.charge SUCCESS 0 0
    api POST "/dead-letter-steps/$DEAD_ID/replay" '{}' >/dev/null
    wait_for_status SUCCEEDED
    ;;
  recovery)
    configure_mock payments.charge DELAY 0 15000
    create_workflow 3
    end=$(( $(date +%s) + 30 ))
    until api GET "/workflow-runs/$RUN_ID" | jq -e '.status == "RUNNING"' >/dev/null; do
      [ "$(date +%s)" -lt "$end" ] || { echo 'Worker never acquired the step' >&2; exit 1; }
      sleep 1
    done
    docker compose kill worker >/dev/null
    configure_mock payments.charge SUCCESS 0 0
    docker compose up -d worker >/dev/null
    wait_for_status SUCCEEDED
    ;;
  *) echo "Usage: $0 {success|retry|dead-letter|recovery}" >&2; exit 2;;
esac

echo "Demo: $MODE"
echo "Project ID: $PROJECT_ID"
echo "API key (shown once): $API_KEY"
echo "Run ID: $RUN_ID"
echo "Final state: $(api GET "/workflow-runs/$RUN_ID" | jq -r .status)"
events
