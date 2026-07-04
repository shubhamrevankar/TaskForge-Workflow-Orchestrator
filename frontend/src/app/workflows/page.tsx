"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { Workflow } from "@/lib/types";
import { formatDate } from "@/lib/format";
import { StateBadge } from "@/components/StateBadge";

export default function WorkflowsPage() {
  const { credentials } = useAuth(); const [items,setItems]=useState<Workflow[]>([]); const [error,setError]=useState(""); const [loading,setLoading]=useState(true);
  useEffect(()=>{ if(!credentials)return; api.workflows(credentials).then(setItems).catch(e=>setError(e.message)).finally(()=>setLoading(false)); },[credentials]);
  return <main className="page"><header className="page-head"><div><p className="eyebrow">Definitions</p><h1>Workflows</h1><p>Immutable, active definitions available to trigger.</p></div><Link className="primary" href="/workflows/new">New workflow</Link></header>{error&&<p className="error">{error}</p>}<section className="panel table-wrap">{loading?<div className="empty">Loading definitions…</div>:items.length===0?<div className="empty"><h2>No workflows yet</h2><p>Create a JSON definition to begin.</p><Link className="primary" href="/workflows/new">Create workflow</Link></div>:<table className="data-table"><thead><tr><th>Name</th><th>Key</th><th>Version</th><th>Status</th><th>Created</th></tr></thead><tbody>{items.map(w=><tr key={w.id}><td><Link href={`/workflows/${w.key}`}><strong>{w.name}</strong></Link></td><td className="mono">{w.key}</td><td>v{w.version}</td><td><StateBadge state={w.status}/></td><td className="muted">{formatDate(w.createdAt)}</td></tr>)}</tbody></table>}</section></main>;
}
