# TaskForge dashboard

Next.js App Router dashboard for workflow definitions, runs, event timelines, workers, dead letters, and operational metrics.

```bash
cp .env.example .env.local
npm install
npm run dev
```

The dashboard expects the TaskForge API at `http://localhost:8080/api/v1` by default. Credentials are held only in React memory and are cleared on reload or disconnect.

Quality gates:

```bash
npm run lint
npm run typecheck
npm test
npm run build
```
