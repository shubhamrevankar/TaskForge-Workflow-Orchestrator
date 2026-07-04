"use client";

import { useCallback, useEffect, useState } from "react";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { Worker } from "@/lib/types";
import { formatDate, shortId } from "@/lib/format";
import { StateBadge } from "@/components/StateBadge";

export default function WorkersPage() {
  const { credentials } = useAuth();
  const [workers, setWorkers] = useState<Worker[]>([]);
  const [error, setError] = useState("");
  const load = useCallback(async () => { if (credentials) try { setWorkers(await api.workers(credentials)); } catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to load workers"); } }, [credentials]);
  useEffect(() => { const initial = setTimeout(() => void load(), 0); const timer = setInterval(() => { if (document.visibilityState === "visible") void load(); }, 5000); return () => { clearTimeout(initial); clearInterval(timer); }; }, [load]);
  return <main className="page"><header className="page-head"><div><p className="eyebrow">Worker pool</p><h1>Worker health</h1><p>Heartbeat age and currently leased work across the execution pool.</p></div></header>{error && <p className="error">{error}</p>}<section className="panel table-wrap">{workers.length === 0 ? <div className="empty"><h2>No registered workers</h2><p>Workers appear after their first heartbeat.</p></div> : <table className="data-table"><thead><tr><th>Worker</th><th>Health</th><th>Heartbeat</th><th>Current step</th></tr></thead><tbody>{workers.map(worker => <tr key={worker.id}><td><strong>{worker.name}</strong></td><td><StateBadge state={worker.stale ? "FAILED" : worker.status} /></td><td>{worker.heartbeatAgeSeconds}s ago<small className="muted" style={{ display: "block" }}>{formatDate(worker.lastHeartbeatAt)}</small></td><td className="mono">{worker.currentStepRunId ? shortId(worker.currentStepRunId) : "Idle"}</td></tr>)}</tbody></table>}</section></main>;
}
