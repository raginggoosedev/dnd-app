/**
 * Where the server lives. Empty (the default) means same origin: the server
 * serves this bundle. Set VITE_API_URL in client/.env to target any server.
 */
const API_URL = (import.meta.env.VITE_API_URL ?? "").replace(/\/+$/, "");

export function apiUrl(path: string): string {
  return `${API_URL}${path}`;
}

export type Health = {
  status: string;
  time: string;
};

export async function getHealth(signal?: AbortSignal): Promise<Health> {
  const res = await fetch(apiUrl("/health"), { signal });
  if (!res.ok) throw new Error(`GET /health returned ${res.status}`);
  return res.json();
}
