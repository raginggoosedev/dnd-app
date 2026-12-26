import js from "@eslint/js";
import { defineConfig } from "eslint/config";
import globals from "globals";
import tseslint from "typescript-eslint";

/**
 * Besides the usual recommended rules, this enforces the API contract on the
 * client: every API call goes through the fetchers generated from
 * api/openapi.yaml into src/api (`mise run generate:client`), which are typed
 * and validate responses with Zod. Anything that could bypass them is an error.
 */
const useGeneratedFetchers =
  "Call the API through the generated fetchers: import { getHealth, ... } from './api'.";

export default defineConfig(
  // Generated code (src/api) and build output aren't linted.
  { ignores: ["dist", "src/api"] },

  js.configs.recommended,
  tseslint.configs.recommended,

  {
    files: ["**/*.{ts,tsx}"],
    languageOptions: { globals: globals.browser },
    rules: {
      // No raw HTTP requests.
      "no-restricted-globals": [
        "error",
        { name: "fetch", message: useGeneratedFetchers },
        { name: "XMLHttpRequest", message: useGeneratedFetchers },
      ],
      "no-restricted-properties": [
        "error",
        { object: "window", property: "fetch", message: useGeneratedFetchers },
        { object: "globalThis", property: "fetch", message: useGeneratedFetchers },
        { object: "self", property: "fetch", message: useGeneratedFetchers },
      ],
      "no-restricted-imports": [
        "error",
        {
          paths: [{ name: "axios", message: useGeneratedFetchers }],
          // Only the src/api index may be imported. Its internals include the raw
          // client (client.get({ url: "/anything" })), which has no types or validation.
          patterns: [
            {
              group: ["**/api/*"],
              message: "Import from './api' (the generated fetchers and types), not its internals.",
            },
          ],
        },
      ],
      // No silencing the type checker around generated types.
      "@typescript-eslint/no-explicit-any": "error",
      "@typescript-eslint/ban-ts-comment": [
        "error",
        { "ts-ignore": true, "ts-expect-error": true, "ts-nocheck": true, "ts-check": false },
      ],
    },
  },

  {
    // Configures the generated client, so it may import its internals.
    files: ["src/api-client.ts"],
    rules: {
      "no-restricted-imports": ["error", { paths: [{ name: "axios", message: useGeneratedFetchers }] }],
    },
  },

  {
    // Tests mock fetch on purpose, so the generated fetchers (and their Zod
    // validation) run against controlled responses.
    files: ["**/*.test.{ts,tsx}", "src/test/**"],
    rules: {
      "no-restricted-globals": "off",
      "no-restricted-properties": "off",
    },
  },

  {
    // Tooling config runs in Node, not the browser.
    files: ["*.config.{js,ts}"],
    languageOptions: { globals: globals.node },
  },
);
