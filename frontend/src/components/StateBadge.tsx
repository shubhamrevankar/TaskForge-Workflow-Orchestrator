const tones: Record<string, string> = { SUCCEEDED: "good", RUNNING: "info", ACTIVE: "good", QUEUED: "info", WAITING: "warn", RETRY_SCHEDULED: "warn", WAITING_FOR_APPROVAL: "warn", FAILED: "bad", DEAD_LETTERED: "bad", CANCELLED: "muted" };
export function StateBadge({ state }: { state: string }) { return <span className={`badge ${tones[state] ?? "muted"}`}>{state.replaceAll("_", " ")}</span>; }
