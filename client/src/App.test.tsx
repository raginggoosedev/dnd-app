import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import App from "./App";
import type { HealthResponse } from "./api";

// Tests mock fetch (not the generated fetchers), so the real client and its Zod
// validation run. Fixtures are typed against the generated types, so they stop
// compiling when the contract changes.
function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

const healthy = { status: "ok", time: "2026-01-01T00:00:00Z" } satisfies HealthResponse;

describe("App", () => {
  it("shows the server as ok when /health succeeds", async () => {
    const fetch = vi.fn().mockResolvedValue(json(healthy));
    vi.stubGlobal("fetch", fetch);
    render(<App />);
    expect(screen.getByText("Checking…")).toBeInTheDocument();
    expect(await screen.findByText("Server ok")).toBeInTheDocument();
    expect((fetch.mock.calls[0][0] as Request).url).toBe("http://localhost/health");
  });

  it("accepts server times with a UTC offset", async () => {
    const withOffset = { status: "ok", time: "2026-12-25T21:08:23.935995663-05:00" } satisfies HealthResponse;
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json(withOffset)));
    render(<App />);
    expect(await screen.findByText("Server ok")).toBeInTheDocument();
  });

  it("shows the server as unreachable when the request fails", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("Failed to fetch")));
    render(<App />);
    expect(await screen.findByText("Server unreachable")).toBeInTheDocument();
    expect(screen.getByText("Failed to fetch")).toBeInTheDocument();
  });

  it("rejects a response that doesn't match the contract", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json({ status: "fine" })));
    render(<App />);
    expect(await screen.findByText("Server unreachable")).toBeInTheDocument();
    expect(screen.getByText("Response doesn't match the API contract")).toBeInTheDocument();
  });

  it("reports HTTP errors", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json({ title: "down" }, 503)));
    render(<App />);
    expect(await screen.findByText('Request failed: {"title":"down"}')).toBeInTheDocument();
  });
});
