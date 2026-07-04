SHELL := /bin/sh

.PHONY: up observability down reset native-up native-down native-demo smoke demo-success demo-retry demo-dead-letter demo-recovery check check-backend check-frontend check-mock e2e load compose-validate

up:
	docker compose up --build -d

observability:
	docker compose --profile observability up --build -d

down:
	docker compose --profile observability down

reset:
	docker compose --profile observability down --volumes --remove-orphans

native-up:
	./scripts/native-demo.sh up

native-down:
	./scripts/native-demo.sh down

native-demo:
	TASKFORGE_WORKFLOW_MOCK_URL=http://localhost:8081 ./scripts/demo.sh success

smoke:
	./scripts/demo.sh success

demo-success:
	./scripts/demo.sh success

demo-retry:
	./scripts/demo.sh retry

demo-dead-letter:
	./scripts/demo.sh dead-letter

demo-recovery:
	./scripts/demo.sh recovery

check: compose-validate check-backend check-frontend check-mock

check-backend:
	cd backend && ./gradlew clean check --no-daemon

check-frontend:
	cd frontend && npm run lint && npm run typecheck && npm test && npm run build

check-mock:
	cd mock-service && ./gradlew clean check --no-daemon

e2e:
	cd frontend && npm run test:e2e

load:
	k6 run load/k6-trigger.js

compose-validate:
	docker compose --profile observability config --quiet
