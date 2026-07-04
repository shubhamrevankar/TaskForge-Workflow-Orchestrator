"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { DeadLetter } from "@/lib/types";
import { formatDate, shortId } from "@/lib/format";
import { StateBadge } from "@/components/StateBadge";

export default function DeadLetterPage() {
  const { credentials } = useAuth(); const [items, setItems] = useState<DeadLetter[]>([]); const [error, setError] = useState(""); const [busy, setBusy] = useState<string | null>(null);
  const load = useCallback(async () => { if (credentials) try { setItems(await api.deadLetters(credentials)); } catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to load dead letters"); } }, [credentials]);
  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);
  async function replay(item: DeadLetter) { if (!credentials || !window.confirm(`Replay failed step ${shortId(item.stepRunId)}?`)) return; setBusy(item.id); setError(""); try { await api.replay(credentials, item.id); await load(); } catch (cause) { setError(cause instanceof Error ? cause.message : "Replay failed"); } finally { setBusy(null); } }
  return <main className="page"><header className="page-head"><div><p className="eyebrow">Failure isolation</p><h1>Dead-letter queue</h1><p>Exhausted and permanent failures retained for investigation and replay.</p></div></header>{error && <p className="error">{error}</p>}<section className="panel table-wrap">{items.length === 0 ? <div className="empty"><h2>Queue is clear</h2><p>No steps currently require operator intervention.</p></div> : <table className="data-table"><thead><tr><th>Run / step</th><th>Reason</th><th>Created</th><th>Status</th><th>Action</th></tr></thead><tbody>{items.map(item => <tr key={item.id}><td><Link className="mono" href={`/runs/${item.workflowRunId}`}>{shortId(item.workflowRunId)}</Link><small className="mono muted" style={{ display: "block" }}>step {shortId(item.stepRunId)}</small></td><td><strong>{item.reason.replaceAll("_", " ")}</strong><small className="muted" style={{ display: "block" }}>{item.lastError}</small></td><td>{formatDate(item.createdAt)}</td><td><StateBadge state={item.replayed ? "SUCCEEDED" : "DEAD_LETTERED"} /></td><td><button className="secondary" disabled={item.replayed || busy === item.id} onClick={() => void replay(item)}>{busy === item.id ? "Replaying…" : "Replay"}</button></td></tr>)}</tbody></table>}</section></main>;
}
