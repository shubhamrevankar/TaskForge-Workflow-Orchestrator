# ADR 0003: Parallel fork/join with ALL_SUCCESS

Status: accepted

Successful nodes evaluate every outgoing edge. A target is ready only when every predecessor has a succeeded step run. Activation uses a partial unique index plus `INSERT ... ON CONFLICT DO NOTHING`, so racing predecessors queue a join once. Fork children are written with independent outbox messages in the completing transaction. Multi-input joins receive a deterministic object keyed by sorted predecessor key. Any exhausted branch fails the whole run; cancellation remains run-wide. Only `ALL_SUCCESS` is supported so no partial-success ambiguity is hidden.
