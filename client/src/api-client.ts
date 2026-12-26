import { ZodError } from "zod";
import type { CreateClientConfig } from "./api/client.gen";

/**
 * Runtime settings for the generated API client (src/api), plus helpers for
 * code that calls it. The generated client calls createClientConfig() once
 * when it is created.
 *
 * Base URL: VITE_API_URL from client/.env, or the client's own origin when
 * empty (the default single-stack setup).
 */
const baseUrl = (import.meta.env.VITE_API_URL ?? "").replace(/\/+$/, "") || "/";

export const createClientConfig: CreateClientConfig = (config) => ({
  ...config,
  baseUrl,
  // Fetchers return the response data or throw (HTTP errors, network
  // failures, and responses that don't match the contract).
  throwOnError: true,
});

/** The full URL of an API path, e.g. "/health" or "http://localhost:8080/health". */
export function apiUrl(path: string): string {
  return baseUrl === "/" ? path : `${baseUrl}${path}`;
}

/** A readable message for anything a generated fetcher throws. */
export function apiErrorMessage(error: unknown): string {
  // The response arrived but doesn't match api/openapi.yaml.
  if (error instanceof ZodError) return "Response doesn't match the API contract";
  // Network failures (TypeError: Failed to fetch) and other thrown errors.
  if (error instanceof Error) return error.message;
  // Non-2xx responses: the generated client throws the response body itself.
  return `Request failed: ${typeof error === "string" ? error : JSON.stringify(error)}`;
}
