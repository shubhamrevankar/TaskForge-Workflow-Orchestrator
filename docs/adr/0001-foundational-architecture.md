# ADR 0001: Foundational architecture

- Status: Accepted
- Date: 2026-07-04

## Context

TaskForge needs durable workflow state, asynchronous task delivery, failure recovery, and a demonstrable operations interface without taking on premature microservice complexity.

## Decision

- Use a modular monolith in a monorepo with separate backend, frontend, and deterministic mock-service applications.
- Use Java 21 and Spring Boot for the backend and Next.js App Router with TypeScript for the dashboard.
- Treat PostgreSQL as the source of truth and use Flyway for all schema changes.
- Use Redis Streams as an at-least-once delivery layer, never as the authoritative workflow state store.
- Use a transactional outbox for PostgreSQL-to-Redis handoff.
- Use conditional PostgreSQL updates, leases, and fencing tokens for concurrency control.
- Keep v1 workflow topology linear and immutable by version. DAG and fork/join behavior are post-v1 work.
- Use project-scoped, hashed API keys in v1. Add standards-based identity and RBAC after v1.
- Run external calls outside database transactions and propagate stable idempotency identifiers to downstream systems.
- Use Docker Compose for the v1 local runtime.

## Consequences

- Queue messages may be delivered more than once, so all state transitions and external integrations must tolerate duplicates.
- A worker can fail after an external side effect but before recording completion. TaskForge cannot truthfully guarantee exactly-once external execution; cooperating downstream services must honor idempotency keys.
- The modular monolith keeps transactions and local development manageable while package boundaries preserve a path to later extraction if evidence supports it.
- Active workflow versions cannot be edited in place. A workflow run always remains attached to the immutable version it started with.

## Superseding this decision

Any change to the source of truth, delivery semantics, transaction boundaries, workflow topology, or identity model requires a new ADR with migration and compatibility consequences.

