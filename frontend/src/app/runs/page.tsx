"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { PageResponse, WorkflowRun } from "@/lib/types";
import { formatDate, shortId } from "@/lib/format";
import { StateBadge } from "@/components/StateBadge";

export default function RunsPage(){const{credentials}=useAuth();const[data,setData]=useState<PageResponse<WorkflowRun>|null>(null);const[page,setPage]=useState(0);const[error,setError]=useState("");useEffect(()=>{if(credentials)api.runs(credentials,page).then(setData).catch(e=>setError(e.message))},[credentials,page]);return <main className="page"><header className="page-head"><div><p className="eyebrow">Execution history</p><h1>Workflow runs</h1><p>Newest durable executions across this project.</p></div></header>{error&&<p className="error">{error}</p>}<section className="panel table-wrap">{!data?<div className="empty">Loading runs…</div>:data.items.length===0?<div className="empty"><h2>No runs yet</h2><p>Trigger a workflow to see its execution here.</p></div>:<><table className="data-table"><thead><tr><th>Run</th><th>Status</th><th>Idempotency</th><th>Started</th></tr></thead><tbody>{data.items.map(run=><tr key={run.id}><td><Link className="mono" href={`/runs/${run.id}`}>{shortId(run.id)}</Link></td><td><StateBadge state={run.status}/></td><td className="mono muted">{run.idempotencyKey??"—"}</td><td className="muted">{formatDate(run.startedAt)}</td></tr>)}</tbody></table><div className="pagination"><button className="secondary" disabled={page===0} onClick={()=>setPage(p=>p-1)}>Previous</button><span>Page {page+1} of {Math.max(data.totalPages,1)}</span><button className="secondary" disabled={page+1>=data.totalPages} onClick={()=>setPage(p=>p+1)}>Next</button></div></>}</section></main>}
