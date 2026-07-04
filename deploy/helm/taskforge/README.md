# TaskForge Helm chart

This chart expects externally managed PostgreSQL and Redis. Create the database secret with `username` and `password`, render with `helm lint`/`helm template`, and deploy only immutable image tags. Flyway runs on API startup; for large migrations, scale API to one or use an organization-controlled pre-deploy migration job before rolling pods. Workers have a 180-second termination budget and API schedulers are safe across replicas through database locks/constraints. The default NetworkPolicy must be narrowed to actual database/Redis/ingress namespaces or CIDRs in production.

For a local kind rehearsal, load locally built images, provide development PostgreSQL/Redis endpoints, install the chart, wait for rollout, run `scripts/demo.sh success`, scale workers, and restart deployments while observing leases. Production should add TLS, pod topology spread, external secret synchronization, image signatures, and environment-specific egress policy.
