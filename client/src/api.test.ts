import { describe, expect, it, vi } from "vitest";

// api.ts reads VITE_API_URL when the module loads, so re-import it per test.
async function loadApi(apiUrl?: string) {
  vi.resetModules();
  if (apiUrl !== undefined) vi.stubEnv("VITE_API_URL", apiUrl);
  return import("./api");
}

describe("apiUrl", () => {
  it("is same-origin when VITE_API_URL is empty", async () => {
    const { apiUrl } = await loadApi("");
    expect(apiUrl("/health")).toBe("/health");
  });

  it("prefixes VITE_API_URL and drops trailing slashes", async () => {
    const { apiUrl } = await loadApi("https://api.example.com//");
    expect(apiUrl("/health")).toBe("https://api.example.com/health");
  });
});

describe("getHealth", () => {
  it("returns the parsed body on success", async () => {
    const body = { status: "ok", time: "2026-01-01T00:00:00Z" };
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify(body))));
    const { getHealth } = await loadApi("");
    await expect(getHealth()).resolves.toEqual(body);
    expect(fetch).toHaveBeenCalledWith("/health", expect.anything());
  });

  it("throws on a non-2xx response", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response("", { status: 503 })));
    const { getHealth } = await loadApi("");
    await expect(getHealth()).rejects.toThrow("GET /health returned 503");
  });
});
