# Contributing

Use Java 21, Node 20+, Docker Compose v2, and the checked-in Gradle/npm lock files. Make one cohesive change at a time, add tests for behavior and failure paths, run `make check`, and keep migrations append-only. Never rewrite an applied Flyway migration or commit credentials/generated API keys.

Commit messages follow Conventional Commits (`feat(scope):`, `fix(scope):`, `docs:`, `test:`, `build:`). Public API/schema changes require an ADR describing invariants, compatibility, rollout, and rollback. Keep PostgreSQL authoritative, assume duplicate queue delivery, and preserve project scoping in every query/background job.

Pull requests should state the user-visible outcome, migrations/configuration, tests performed, recovery/rollback, and any security or performance implications. Add screenshots only when UI behavior changes and redact all identifiers/keys.
