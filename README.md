# TaskForge — Durable Workflow Orchestration Platform

TaskForge is a planned workflow orchestration platform for defining, triggering, monitoring, retrying, and recovering durable multi-step workflows.

The repository is currently at its specification baseline. Product behavior will be implemented milestone by milestone according to:

- [Product specification](IDEA.md)
- [Comprehensive implementation plan](IMPLEMENTATION_PLAN.md)
- [Architecture decisions](docs/adr/)

## Planned stack

- Java 21 and Spring Boot
- PostgreSQL and Flyway
- Redis Streams
- Next.js and TypeScript
- Docker Compose
- JUnit 5, Testcontainers, browser tests, and k6

Setup and runtime instructions will be added with the milestones that introduce executable components. The README intentionally makes no claim that the platform is runnable yet.

