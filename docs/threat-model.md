# Threat model

Protected assets are API/OIDC credentials, tenant workflow metadata/payloads, execution authority, billing usage, and audit evidence. Trust boundaries exist at browsers, identity provider/JWKS, API, PostgreSQL, Redis, workers, external HTTP targets, callbacks, and cluster ingress/egress.

Primary threats and controls:

- Cross-tenant IDOR: project ownership resolution, non-enumerating 404s, organization foreign keys, permission checks, and isolation tests.
- Token/key theft: hash-only API keys, expiry/revocation, TLS, PKCE, issuer/signature/expiry/audience validation, no browser persistence.
- Replay/duplicate execution: trigger constraints, durable inbox, leases/fencing, stable downstream operation keys; external exactly-once is never assumed.
- SSRF/data exfiltration: production URL allowlists/egress NetworkPolicy are required; embedded secret-shaped config fields are rejected and responses are bounded.
- Queue/database tampering: Redis is untrusted delivery; database state gates execution. Least-privilege credentials, encryption, backups, and audit export are deployment duties.
- Privilege escalation: named permissions, deny-by-default tokens, membership audit, service accounts without mounted Kubernetes tokens.
- Billing fraud: append-only source-unique usage ledger and reconciliation before invoices.

Before internet exposure, independently review OIDC audience/claims, webhook authentication, URL allowlists, RLS feasibility, Helm egress, secret manager integration, rate limits, and incident response. Payment card data is out of scope.
