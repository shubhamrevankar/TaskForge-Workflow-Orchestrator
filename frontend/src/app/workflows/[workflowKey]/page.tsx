"use client";

import Link from "next/link";
import { FormEvent, useEffect, useId, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import type { Workflow } from "@/lib/types";
import { JsonViewer } from "@/components/JsonViewer";
import { StateBadge } from "@/components/StateBadge";

export default function WorkflowDetail(){const{workflowKey}=useParams<{workflowKey:string}>();const{credentials}=useAuth();const router=useRouter();const generatedId=useId();const[item,setItem]=useState<Workflow|null>(null);const[input,setInput]=useState('{"orderId":"ORD-1001"}');const[idem,setIdem]=useState(`demo-${generatedId.replaceAll(":","")}`);const[error,setError]=useState("");const[busy,setBusy]=useState(false);useEffect(()=>{if(credentials)api.workflow(credentials,workflowKey).then(setItem).catch(e=>setError(e.message))},[credentials,workflowKey]);async function trigger(e:FormEvent){e.preventDefault();if(!credentials)return;setBusy(true);setError("");try{const run=await api.trigger(credentials,workflowKey,JSON.parse(input),idem);router.push(`/runs/${run.id}`)}catch(cause){setError(cause instanceof Error?cause.message:"Unable to trigger") }finally{setBusy(false)}}if(!item)return <main className="page">{error?<p className="error">{error}</p>:"Loading workflow…"}</main>;return <main className="page stack-lg"><header className="page-head"><div><p className="eyebrow">Workflow · v{item.version}</p><h1>{item.name}</h1><p className="mono">{item.key}</p></div><StateBadge state={item.status}/></header><div className="detail-grid"><section className="panel section"><div className="section-title"><h2>Active definition</h2><Link href="/workflows" className="text-button">All workflows</Link></div><JsonViewer value={item.definition}/></section><form className="panel section stack" onSubmit={trigger}><div className="section-title"><h2>Trigger run</h2></div><label>Idempotency key<input value={idem} onChange={e=>setIdem(e.target.value)} required/></label><label>Workflow input<textarea style={{minHeight:180}} value={input} onChange={e=>setInput(e.target.value)} spellCheck={false}/></label>{error&&<p className="error">{error}</p>}<button className="primary" disabled={busy}>{busy?"Starting…":"Start workflow"}</button></form></div></main>}
