#!/bin/sh
set -eu

ROOT=$(cd -- "$(dirname "$0")/.." && pwd)
RUNTIME="$ROOT/.docker/native"
POSTGRES_CONTAINER=taskforge-native-postgres
REDIS_CONTAINER=taskforge-native-redis

port_free() {
  if lsof -nP -iTCP:"$1" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port $1 is already in use. Stop that process, then run make native-up again." >&2
    exit 1
  fi
}

start_container() {
  name=$1
  shift
  if docker container inspect "$name" >/dev/null 2>&1; then
    docker start "$name" >/dev/null
  else
    docker run -d --name "$name" "$@" >/dev/null
  fi
}

wait_url() {
  url=$1
  label=$2
  attempts=0
  until curl -fsS "$url" >/dev/null 2>&1; do
    attempts=$((attempts + 1))
    if [ "$attempts" -ge 90 ]; then
      echo "$label did not become ready. Inspect $RUNTIME/*.log" >&2
      exit 1
    fi
    sleep 1
  done
}

stop_pid() {
  file=$1
  if [ -f "$file" ]; then
    pid=$(cat "$file")
    pkill -TERM -P "$pid" >/dev/null 2>&1 || true
    kill "$pid" >/dev/null 2>&1 || true
    rm -f "$file"
  fi
}

up() {
  command -v docker >/dev/null
  command -v java >/dev/null
  command -v npm >/dev/null
  command -v curl >/dev/null
  port_free 5432
  port_free 6379
  port_free 8080
  port_free 8081
  port_free 3100
  mkdir -p "$RUNTIME"

  start_container "$POSTGRES_CONTAINER" -e POSTGRES_DB=taskforge -e POSTGRES_USER=taskforge \
    -e POSTGRES_PASSWORD=taskforge -p 5432:5432 pgvector/pgvector:0.8.1-pg16
  start_container "$REDIS_CONTAINER" -p 6379:6379 redis:7.4.5-alpine

  attempts=0
  until docker exec "$POSTGRES_CONTAINER" pg_isready -U taskforge -d taskforge >/dev/null 2>&1; do
    attempts=$((attempts + 1)); [ "$attempts" -lt 60 ] || exit 1; sleep 1
  done

  (cd "$ROOT/backend" && ./gradlew bootJar --no-daemon)
  (cd "$ROOT/mock-service" && ./gradlew bootJar --no-daemon)
  (cd "$ROOT/frontend" && npm run build)

  nohup java -jar "$ROOT/mock-service/build/libs/taskforge-mock-service-2.0.0.jar" \
    >"$RUNTIME/mock-service.log" 2>&1 & echo $! >"$RUNTIME/mock-service.pid"
  nohup env TASKFORGE_ALLOWED_ORIGINS=http://localhost:3100 TASKFORGE_REDIS_WORKER_ENABLED=true \
    TASKFORGE_OUTBOX_PUBLISHER_ENABLED=true TASKFORGE_RETRY_SCHEDULER_ENABLED=true \
    TASKFORGE_RECOVERY_SCHEDULER_ENABLED=true TASKFORGE_SCHEDULES_ENABLED=true \
    java -jar "$ROOT/backend/build/libs/taskforge-backend-2.0.0.jar" \
    >"$RUNTIME/backend.log" 2>&1 & echo $! >"$RUNTIME/backend.pid"
  (cd "$ROOT/frontend" && nohup env PORT=3100 npm run start >"$RUNTIME/frontend.log" 2>&1 & echo $! >"$RUNTIME/frontend.pid")

  wait_url http://localhost:8081/actuator/health/readiness "Mock service"
  wait_url http://localhost:8080/actuator/health/readiness "Backend"
  wait_url http://localhost:3100 "Frontend"
  echo "TaskForge is ready at http://localhost:3100"
  echo "Run: make native-demo"
}

down() {
  stop_pid "$RUNTIME/frontend.pid"
  stop_pid "$RUNTIME/backend.pid"
  stop_pid "$RUNTIME/mock-service.pid"
  docker stop "$POSTGRES_CONTAINER" "$REDIS_CONTAINER" >/dev/null 2>&1 || true
  echo "Native TaskForge demo stopped. PostgreSQL data is retained in its container."
}

case "${1:-}" in
  up) up ;;
  down) down ;;
  *) echo "Usage: $0 {up|down}" >&2; exit 2 ;;
esac
