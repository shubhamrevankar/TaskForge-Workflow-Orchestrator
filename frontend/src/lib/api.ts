import type { ApiProblem, Credentials, DashboardMetrics, DeadLetter, PageResponse, Project, StepRun, Worker, Workflow, WorkflowEvent, WorkflowRun } from "./types";

const API_URL = process.env.NEXT_PUBLIC_TASKFORGE_API_URL ?? "http://localhost:8080/api/v1";

export class ApiError extends Error {
  constructor(message: string, public readonly status: number, public readonly problem?: ApiProblem) { super(message); }
}

async function request<T>(path: string, init: RequestInit = {}, credentials?: Credentials): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set("Content-Type", "application/json");
  if (credentials) headers.set("Authorization", `Bearer ${credentials.apiKey}`);
  const response = await fetch(`${API_URL}${path}`, { ...init, headers, cache: "no-store" });
  if (!response.ok) {
    const problem = await response.json().catch(() => undefined) as ApiProblem | undefined;
    throw new ApiError(problem?.message ?? `Request failed with status ${response.status}`, response.status, problem);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

export const api = {
  createProject: (name: string, key: string) => request<Project>("/projects", { method: "POST", body: JSON.stringify({ name, key }) }),
  workflows: (c: Credentials) => request<Workflow[]>(`/projects/${c.projectId}/workflows`, {}, c),
  workflow: (c: Credentials, key: string) => request<Workflow>(`/projects/${c.projectId}/workflows/${encodeURIComponent(key)}`, {}, c),
  createWorkflow: (c: Credentials, definition: unknown) => request<Workflow>(`/projects/${c.projectId}/workflows`, { method: "POST", body: JSON.stringify(definition) }, c),
  trigger: (c: Credentials, key: string, input: unknown, idempotencyKey: string) => request<WorkflowRun>(`/projects/${c.projectId}/workflows/${encodeURIComponent(key)}/runs`, { method: "POST", headers: { "Idempotency-Key": idempotencyKey }, body: JSON.stringify(input) }, c),
  runs: (c: Credentials, page = 0) => request<PageResponse<WorkflowRun>>(`/projects/${c.projectId}/workflow-runs?page=${page}&size=20`, {}, c),
  run: (c: Credentials, id: string) => request<WorkflowRun>(`/workflow-runs/${id}`, {}, c),
  events: (c: Credentials, id: string) => request<WorkflowEvent[]>(`/workflow-runs/${id}/events`, {}, c),
  cancel: (c: Credentials, id: string) => request<WorkflowRun>(`/workflow-runs/${id}/cancel`, { method: "POST" }, c),
  approve: (c: Credentials, id: string, comment?: string) => request<StepRun>(`/step-runs/${id}/approve`, { method: "POST", body: JSON.stringify({ comment }) }, c),
  reject: (c: Credentials, id: string, comment?: string) => request<StepRun>(`/step-runs/${id}/reject`, { method: "POST", body: JSON.stringify({ comment }) }, c),
  workers: (c: Credentials) => request<Worker[]>("/workers", {}, c),
  deadLetters: (c: Credentials) => request<DeadLetter[]>(`/projects/${c.projectId}/dead-letter-steps`, {}, c),
  replay: (c: Credentials, id: string) => request<{ status: string; stepRunId: string }>(`/dead-letter-steps/${id}/replay`, { method: "POST" }, c),
  metrics: (c: Credentials) => request<DashboardMetrics>(`/projects/${c.projectId}/dashboard/metrics`, {}, c),
};
