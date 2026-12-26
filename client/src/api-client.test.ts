import { describe, expect, it, vi } from "vitest";
import { z } from "zod";

// api-client.ts reads VITE_API_URL when the module loads, so re-import it per test.
async function loadApiClient(apiUrl: string) {
  vi.resetModules();
  vi.stubEnv("VITE_API_URL", apiUrl);
  return import("./api-client");
}

describe("apiUrl", () => {
  it("is same-origin when VITE_API_URL is empty", async () => {
    const { apiUrl } = await loadApiClient("");
    expect(apiUrl("/health")).toBe("/health");
  });

  it("prefixes VITE_API_URL and drops trailing slashes", async () => {
    const { apiUrl } = await loadApiClient("https://api.example.com//");
    expect(apiUrl("/health")).toBe("https://api.example.com/health");
  });
});

describe("apiErrorMessage", () => {
  it("reports contract mismatches", async () => {
    const { apiErrorMessage } = await loadApiClient("");
    const error = z.object({ status: z.string() }).safeParse({}).error;
    expect(apiErrorMessage(error)).toBe("Response doesn't match the API contract");
  });

  it("passes through error messages (e.g. network failures)", async () => {
    const { apiErrorMessage } = await loadApiClient("");
    expect(apiErrorMessage(new TypeError("Failed to fetch"))).toBe("Failed to fetch");
  });

  it("describes HTTP error bodies", async () => {
    const { apiErrorMessage } = await loadApiClient("");
    expect(apiErrorMessage({ title: "down" })).toBe('Request failed: {"title":"down"}');
  });
});
