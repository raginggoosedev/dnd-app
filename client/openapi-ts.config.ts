import { defineConfig } from "@hey-api/openapi-ts";

/**
 * Generates the API client from the contract into src/api: TypeScript types,
 * Zod schemas, and one fetcher per operation that validates its request and
 * response. Run with `mise run generate:client`; the output is committed and
 * src/api is wiped and rewritten on every run, so never edit it by hand.
 */
export default defineConfig({
  input: "../api/openapi.yaml",
  output: {
    path: "src/api",
    header: "// Generated from api/openapi.yaml by `mise run generate:client`. Do not edit.",
  },
  plugins: [
    // Fetch-based client, copied into src/api so it always matches this generator
    // version. Base URL and other runtime settings come from src/api-client.ts.
    { name: "@hey-api/client-fetch", runtimeConfigPath: "./src/api-client" },
    "@hey-api/typescript",
    // OpenAPI date-time is RFC 3339, which allows UTC offsets ("-05:00") as well as "Z".
    { name: "zod", dates: { offset: true } },
    // One fetcher per operation; validates requests and responses with the Zod schemas.
    { name: "@hey-api/sdk", validator: true },
  ],
});
