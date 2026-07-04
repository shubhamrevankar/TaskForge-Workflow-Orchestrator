# Security policy

Do not open a public issue for a suspected vulnerability. Report it privately to the repository owner with affected revision, reproduction, impact, and suggested mitigation. Do not include real credentials or third-party data.

TaskForge stores only API-key hashes and shows plaintext once. Treat workflow inputs/outputs and HTTP responses as sensitive operational data even though they are not intended for secrets. Rotate a key immediately if exposed, revoke the old key, remove it from logs/history, and review access events. Supported releases and disclosure contacts should be updated before a public production deployment.
