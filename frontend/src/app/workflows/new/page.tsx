"use client";

import { FormEvent, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { useAuth } from "@/lib/auth";

const sample = `{
  "key": "order_fulfillment",
  "name": "Order Fulfillment",
  "description": "Validate and fulfill a customer order",
  "startStep": "validate_order",
  "steps": [
    {
      "key": "validate_order",
      "name": "Validate Order",
      "type": "HTTP",
      "nextStep": "send_confirmation",
      "config": { "method": "POST", "url": "http://mock-service:8081/orders/validate" },
      "retryPolicy": { "maxAttempts": 3, "backoffType": "EXPONENTIAL", "initialDelaySeconds": 5, "maxDelaySeconds": 60 },
      "timeoutSeconds": 30
    },
    {
      "key": "send_confirmation",
      "name": "Send Confirmation",
      "type": "HTTP",
      "nextStep": null,
      "config": { "method": "POST", "url": "http://mock-service:8081/email/send" },
      "retryPolicy": { "maxAttempts": 3, "backoffType": "FIXED", "initialDelaySeconds": 10, "maxDelaySeconds": 10 },
      "timeoutSeconds": 30
    }
  ]
}`;

export default function NewWorkflowPage(){const{credentials}=useAuth();const router=useRouter();const[text,setText]=useState(sample);const[error,setError]=useState("");const[busy,setBusy]=useState(false);async function submit(e:FormEvent){e.preventDefault();if(!credentials)return;setError("");setBusy(true);try{const value=JSON.parse(text);const workflow=await api.createWorkflow(credentials,value);router.push(`/workflows/${workflow.key}`)}catch(cause){if(cause instanceof SyntaxError)setError(`Invalid JSON: ${cause.message}`);else if(cause instanceof ApiError)setError([cause.message,...(cause.problem?.violations?.map(v=>`${v.field}: ${v.message}`)??[])].join(" · "));else setError("Unable to create workflow")}finally{setBusy(false)}}return <main className="page"><header className="page-head"><div><p className="eyebrow">Authoring</p><h1>New workflow</h1><p>The server validates topology, configuration, retry policy, and secrets.</p></div></header><form className="panel form-panel stack" onSubmit={submit}><label>Workflow definition<textarea value={text} onChange={e=>setText(e.target.value)} spellCheck={false} aria-describedby="definition-help"/></label><p id="definition-help" className="muted">v1 accepts one finite linear path. Active versions are immutable.</p>{error&&<p className="error" role="alert">{error}</p>}<div className="row-actions"><button className="primary" disabled={busy}>{busy?"Validating…":"Validate and create"}</button><button type="button" className="secondary" onClick={()=>setText(sample)}>Restore example</button></div></form></main>}
