"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useAuth } from "@/lib/auth";
import { ConnectPanel } from "./ConnectPanel";

const links = [
  ["/", "Overview"], ["/workflows", "Workflows"], ["/runs", "Runs"],
  ["/workers", "Workers"], ["/dead-letter", "Dead letter"], ["/metrics", "Metrics"],
] as const;

export function AppShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const { credentials, disconnect } = useAuth();
  if (!credentials) return <ConnectPanel />;
  return (
    <div className="shell">
      <aside className="sidebar">
        <Link href="/" className="brand"><span className="brand-mark">TF</span><span>TaskForge<small>Control plane</small></span></Link>
        <nav aria-label="Primary navigation">
          {links.map(([href, label]) => <Link key={href} href={href} className={pathname === href || (href !== "/" && pathname.startsWith(href)) ? "active" : ""}>{label}</Link>)}
        </nav>
        <div className="sidebar-foot"><small>Project</small><code>{credentials.projectId.slice(0, 12)}…</code><button className="text-button" onClick={disconnect}>Disconnect</button></div>
      </aside>
      <div className="workspace"><header className="topbar"><span>Operations workspace</span><span className="live"><i /> Live API</span></header>{children}</div>
    </div>
  );
}
