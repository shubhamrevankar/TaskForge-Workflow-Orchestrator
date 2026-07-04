"use client";

import Link from "next/link";
import { useAuth } from "@/lib/auth";

export default function Home() {
  const { credentials } = useAuth();
  return (
    <main className="page stack-lg">
      <section className="hero panel">
        <div>
          <p className="eyebrow">Durable execution control plane</p>
          <h1>See every transition. Recover every interrupted run.</h1>
          <p className="lede">
            TaskForge keeps workflow state in PostgreSQL and uses Redis only for delivery,
            giving operators an auditable path through retries, approvals, and worker failures.
          </p>
        </div>
        <div className="hero-status" aria-label="Connection status">
          <span className="pulse" />
          <div><strong>Control plane connected</strong><small>Project {credentials?.projectId.slice(0, 8)}</small></div>
        </div>
      </section>
      <section className="quick-grid" aria-label="Primary actions">
        <Link className="action-card" href="/workflows/new"><span>01</span><h2>Define a workflow</h2><p>Validate and activate a versioned linear workflow.</p></Link>
        <Link className="action-card" href="/runs"><span>02</span><h2>Inspect execution</h2><p>Follow step attempts and durable event history.</p></Link>
        <Link className="action-card" href="/workers"><span>03</span><h2>Check recovery</h2><p>Review heartbeats, stale workers, and dead letters.</p></Link>
      </section>
      <section className="principles panel">
        <div><span className="metric">DB</span><strong>PostgreSQL is truth</strong><p>State survives API, queue, and worker restarts.</p></div>
        <div><span className="metric">≥1</span><strong>At-least-once delivery</strong><p>Leases and idempotency make duplicates safe.</p></div>
        <div><span className="metric">↻</span><strong>Failure is visible</strong><p>Every retry, recovery, and replay is an event.</p></div>
      </section>
    </main>
  );
}
