export type Credentials = { projectId: string; apiKey: string };
export type Project = { id: string; name: string; key: string; createdAt: string; apiKey: string };
export type Workflow = {
  id: string; projectId: string; key: string; name: string; description?: string;
  version: number; status: string; definition: Record<string, unknown>; createdAt: string;
};
export type StepRun = {
  id: string; stepKey: string; status: string; attemptCount: number; maxAttempts: number;
  input?: unknown; output?: unknown; errorMessage?: string; nextRetryAt?: string;
  startedAt?: string; completedAt?: string;
};
export type WorkflowRun = {
  id: string; projectId: string; workflowDefinitionId: string; workflowVersionId: string;
  idempotencyKey?: string; status: string; input: unknown; output?: unknown;
  startedAt?: string; completedAt?: string; createdAt: string; steps: StepRun[];
};
export type WorkflowEvent = {
  id: string; stepRunId?: string; sequenceNumber: number; eventType: string;
  message: string; metadata?: unknown; createdAt: string;
};
export type PageResponse<T> = { items: T[]; page: number; size: number; totalElements: number; totalPages: number };
export type ApiProblem = { code?: string; message?: string; violations?: { field: string; message: string }[] };
export type Worker = { id: string; name: string; status: string; lastHeartbeatAt: string; heartbeatAgeSeconds: number; stale: boolean; currentStepRunId?: string };
export type DeadLetter = { id: string; workflowRunId: string; stepRunId: string; reason: string; lastError?: string; replayed: boolean; replayStepRunId?: string; createdAt: string; replayedAt?: string };
export type DashboardMetrics = { activeWorkflows: number; successfulWorkflows: number; failedWorkflows: number; retryCount: number; deadLetterCount: number; averageRunDurationSeconds: number; activeWorkers: number; staleWorkers: number; pendingOutboxMessages: number };
