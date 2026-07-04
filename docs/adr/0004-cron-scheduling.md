# ADR 0004: Timezone-aware cron scheduling

Schedules reference a project workflow key, carry an IANA timezone and six-field Spring cron expression, and persist the next UTC occurrence. Due rows are claimed with `FOR UPDATE SKIP LOCKED`; each trigger key is `schedule:<schedule-id>:<occurrence>`, making a scheduler race/restart harmless at the run constraint. DST is evaluated by `ZoneId`. `SKIP` advances from now; `FIRE_ONCE` records one overdue occurrence. Overlap is allowed and independently idempotent. Pause prevents claiming; trigger-now uses a unique manual key.
