import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';
import exec from 'k6/execution';

const baseUrl = __ENV.K6_API_URL || 'http://localhost:8080/api/v1';
const projectId = __ENV.K6_PROJECT_ID;
const apiKey = __ENV.K6_API_KEY;
const workflowKey = __ENV.K6_WORKFLOW_KEY;
const triggerCount = Number(__ENV.K6_TRIGGER_COUNT || 1000);
const vus = Number(__ENV.K6_VUS || 25);
const triggerLatency = new Trend('taskforge_trigger_latency', true);
const triggerErrors = new Rate('taskforge_trigger_errors');

if (!projectId || !apiKey || !workflowKey) {
  throw new Error('Set K6_PROJECT_ID, K6_API_KEY, and K6_WORKFLOW_KEY from an isolated smoke project');
}

export const options = {
  scenarios: {
    triggers: { executor: 'shared-iterations', vus, iterations: triggerCount, maxDuration: '10m' },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    taskforge_trigger_errors: ['rate<0.01'],
  },
};

const headers = { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' };

export default function () {
  const n = exec.scenario.iterationInTest;
  const key = `k6-${__ENV.K6_RUN_ID || Date.now()}-${n}`;
  const url = `${baseUrl}/projects/${projectId}/workflows/${workflowKey}/runs`;
  const response = http.post(url, JSON.stringify({ sequence: n }), { headers: { ...headers, 'Idempotency-Key': key } });
  triggerLatency.add(response.timings.duration);
  const ok = check(response, { 'trigger accepted': (r) => r.status === 201 });
  triggerErrors.add(!ok);
  if (!ok) return;

  // Sample idempotency without doubling the full load.
  if (n % 20 === 0) {
    const duplicate = http.post(url, JSON.stringify({ sequence: n }), { headers: { ...headers, 'Idempotency-Key': key } });
    check(duplicate, { 'idempotent retrigger returns same run': (r) => r.status === 201 && r.json('id') === response.json('id') });
  }
  sleep(0.01);
}

export function handleSummary(data) {
  // k6's standard JSON is raw measured evidence; no aspirational values are injected.
  return { stdout: JSON.stringify(data.metrics, null, 2), 'load/results/latest-summary.json': JSON.stringify(data, null, 2) };
}
