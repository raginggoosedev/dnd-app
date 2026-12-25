import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import App from "./App";

describe("App", () => {
  it("shows the server as ok when /health succeeds", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response(JSON.stringify({ status: "ok", time: "2026-01-01T00:00:00Z" }))),
    );
    render(<App />);
    expect(screen.getByText("Checking…")).toBeInTheDocument();
    expect(await screen.findByText("Server ok")).toBeInTheDocument();
  });

  it("shows the server as unreachable when /health fails", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("Failed to fetch")));
    render(<App />);
    expect(await screen.findByText("Server unreachable")).toBeInTheDocument();
    expect(screen.getByText("Failed to fetch")).toBeInTheDocument();
  });
});
