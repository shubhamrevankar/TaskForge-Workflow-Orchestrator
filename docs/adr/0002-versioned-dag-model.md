# ADR 0002: Versioned DAG model

Status: accepted

Explicit immutable edges are stored per workflow version. Existing `next_step_key` values are backfilled and remain readable for v1 history; new definitions may submit `edges`. A graph has one root, is connected and acyclic, and is limited to 200 nodes/1,000 edges. `ALL_SUCCESS` is the only dependency policy initially. A unique `(workflow_run_id, step_definition_id)` constraint is the database-level once-only node activation guard. Rollback leaves the additive edge table unused; historical JSON is not rewritten.
