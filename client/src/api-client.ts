import type { CreateClientConfig } from "./api/client.gen";

/**
 * Runtime settings for the generated API client (src/api). The generated
 * client calls createClientConfig() once when it is created.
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
