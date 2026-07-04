"use client";

import { useCallback, useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { StepRun, WorkflowEvent, WorkflowRun } from "@/lib/types";
import { duration, formatDate, shortId } from "@/lib/format";
import { StateBadge } from "@/components/StateBadge";
import { JsonViewer } from "@/components/JsonViewer";
import { RunTimeline } from "@/components/RunTimeline";

const terminal = new Set(["SUCCEEDED", "FAILED", "CANCELLED", "TIMED_OUT"]);

export default function RunDetail() {
  const { runId } = useParams<{ runId: string }>();
  const { credentials } = useAuth();
  const [run, setRun] = useState<WorkflowRun | null>(null);
  const [events, setEvents] = useState<WorkflowEvent[]>([]);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    if (!credentials) return;
    try {
      const [nextRun, nextEvents] = await Promise.all([api.run(credentials, runId), api.events(credentials, runId)]);
      setRun(nextRun); setEvents(nextEvents);
    } catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to load run"); }
  }, [credentials, runId]);

  useEffect(() => { const timer = setTimeout(() => void load(), 0); return () => clearTimeout(timer); }, [load]);
  useEffect(() => { if (!run || terminal.has(run.status)) return; const timer = setInterval(() => { if (document.visibilityState === "visible") void load(); }, 2000); return () => clearInterval(timer); }, [run, load]);

  async function perform(action: () => Promise<unknown>) {
    setBusy(true); setError("");
    try { await action(); await load(); } catch (cause) { setError(cause instanceof Error ? cause.message : "Action failed"); }
    finally { setBusy(false); }
  }
  async function cancel() { if (credentials && window.confirm("Cancel this workflow and all dispatchable steps?")) await perform(() => api.cancel(credentials, runId)); }
  async function decide(step: StepRun, approved: boolean) { if (!credentials) return; const comment = window.prompt(approved ? "Approval comment (optional)" : "Reason for rejection (optional)") ?? undefined; await perform(() => approved ? api.approve(credentials, step.id, comment) : api.reject(credentials, step.id, comment)); }

  if (!run) return <main className="page">{error ? <p className="error">{error}</p> : "Loading run…"}</main>;
  const approval = run.steps.find(step => step.status === "WAITING_FOR_APPROVAL");
  return <main className="page stack-lg">
    <header className="page-head"><div><p className="eyebrow">Run {shortId(run.id)}</p><h1>Execution detail</h1><p>Started {formatDate(run.startedAt)} · {duration(run.startedAt, run.completedAt)}</p></div><div className="row-actions"><StateBadge state={run.status} />{!terminal.has(run.status) && <button className="danger" disabled={busy} onClick={() => void cancel()}>Cancel run</button>}</div></header>
    {error && <p className="error" role="alert">{error}</p>}
    {approval && <section className="panel section"><div className="section-title"><div><p className="eyebrow">Operator action required</p><h2>{approval.stepKey} is awaiting approval</h2></div><div className="row-actions"><button className="danger" disabled={busy} onClick={() => void decide(approval, false)}>Reject</button><button className="primary" disabled={busy} onClick={() => void decide(approval, true)}>Approve</button></div></div></section>}
    <section className="panel table-wrap"><table className="data-table"><thead><tr><th>Step</th><th>Status</th><th>Attempt</th><th>Timing / error</th></tr></thead><tbody>{run.steps.map(step => <tr key={step.id}><td><strong>{step.stepKey}</strong><small className="mono muted" style={{ display: "block" }}>{shortId(step.id)}</small></td><td><StateBadge state={step.status} /></td><td>{step.attemptCount} / {step.maxAttempts}</td><td className={step.errorMessage ? "error" : "muted"}>{step.errorMessage ?? (step.nextRetryAt ? `Retry ${formatDate(step.nextRetryAt)}` : duration(step.startedAt, step.completedAt))}</td></tr>)}</tbody></table></section>
    <div className="detail-grid"><section className="panel section"><div className="section-title"><h2>Event timeline</h2><span className="muted">{events.length} events</span></div><RunTimeline events={events} /></section><section className="panel section stack"><div><h2>Input</h2><JsonViewer value={run.input} /></div>{run.output !== undefined && <div><h2>Output</h2><JsonViewer value={run.output} /></div>}</section></div>
  </main>;
}
