"use client";

import { FormEvent, useState } from "react";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";

export function ConnectPanel() {
  const { connect } = useAuth();
  const [mode, setMode] = useState<"connect" | "create">("connect");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setError(""); setBusy(true);
    const data = new FormData(event.currentTarget);
    try {
      if (mode === "create") {
        const project = await api.createProject(String(data.get("name")), String(data.get("key")));
        connect({ projectId: project.id, apiKey: project.apiKey });
      } else connect({ projectId: String(data.get("projectId")), apiKey: String(data.get("apiKey")) });
    } catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to connect"); }
    finally { setBusy(false); }
  }

  return <main className="connect-screen"><section className="connect-copy"><span className="brand-mark large">TF</span><p className="eyebrow">TaskForge</p><h1>Operate durable workflows with the failure paths in view.</h1><p>Credentials stay in memory and disappear when this tab reloads or disconnects.</p></section><section className="connect-card panel"><div className="tabs"><button className={mode === "connect" ? "active" : ""} onClick={() => setMode("connect")}>Connect</button><button className={mode === "create" ? "active" : ""} onClick={() => setMode("create")}>New project</button></div><form onSubmit={submit} className="stack">{mode === "create" ? <><label>Project name<input name="name" required maxLength={120} placeholder="Demo Project" /></label><label>Project key<input name="key" required pattern="[a-z][a-z0-9_-]+" placeholder="demo_project" /></label></> : <><label>Project ID<input name="projectId" required placeholder="UUID" /></label><label>API key<input name="apiKey" required type="password" placeholder="tfk_…" /></label></>}{error && <p className="error" role="alert">{error}</p>}<button className="primary" disabled={busy}>{busy ? "Connecting…" : mode === "create" ? "Create and connect" : "Open control plane"}</button></form></section></main>;
}
