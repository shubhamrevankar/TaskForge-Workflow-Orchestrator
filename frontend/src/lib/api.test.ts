import { afterEach, describe, expect, it, vi } from "vitest";
import { api, ApiError } from "./api";

describe("API client", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("sends project credentials and idempotency key", async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ id: "run-1" }), { status: 201, headers: { "Content-Type": "application/json" } }));
    vi.stubGlobal("fetch", fetchMock);
    await api.trigger({ projectId: "project-1", apiKey: "secret" }, "orders", { orderId: 1 }, "order-1");
    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    const headers = init.headers as Headers;
    expect(headers.get("Authorization")).toBe("Bearer secret");
    expect(headers.get("Idempotency-Key")).toBe("order-1");
  });

  it("maps problem responses to ApiError", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify({ message: "Invalid workflow", code: "validation_failed" }), { status: 400, headers: { "Content-Type": "application/json" } })));
    await expect(api.createProject("Demo", "bad key")).rejects.toMatchObject({ status: 400, message: "Invalid workflow" } satisfies Partial<ApiError>);
  });
});
