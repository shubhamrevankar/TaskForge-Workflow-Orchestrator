"use client";

import { useCallback, useEffect, useState } from "react";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { DashboardMetrics } from "@/lib/types";

export default function MetricsPage() {
  const { credentials } = useAuth(); const [data, setData] = useState<DashboardMetrics | null>(null); const [error, setError] = useState("");
  const load = useCallback(async () => { if (credentials) try { setData(await api.metrics(credentials)); } catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to load metrics"); } }, [credentials]);
  useEffect(() => { const initial = setTimeout(() => void load(), 0); const timer = setInterval(() => { if (document.visibilityState === "visible") void load(); }, 5000); return () => { clearTimeout(initial); clearInterval(timer); }; }, [load]);
  const cards = data ? [["Active workflows", data.activeWorkflows], ["Successful runs", data.successfulWorkflows], ["Failed runs", data.failedWorkflows], ["Retries", data.retryCount], ["Dead letters", data.deadLetterCount], ["Avg. duration", `${data.averageRunDurationSeconds.toFixed(2)}s`], ["Active workers", data.activeWorkers], ["Stale workers", data.staleWorkers], ["Pending outbox", data.pendingOutboxMessages]] : [];
  return <main className="page"><header className="page-head"><div><p className="eyebrow">Project telemetry</p><h1>Operational metrics</h1><p>Bounded database aggregates for the current project and delivery plane.</p></div></header>{error && <p className="error">{error}</p>}{!data ? <section className="panel empty">Loading metrics…</section> : <section className="metrics-grid">{cards.map(([label, value]) => <article className="metric-card panel" key={label}><p>{label}</p><strong>{value}</strong></article>)}</section>}</main>;
}
