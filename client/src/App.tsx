import { useEffect, useState } from "react";
import { getHealth, type HealthResponse } from "./api";
import { apiErrorMessage, apiUrl } from "./api-client";

type State =
  | { kind: "loading" }
  | { kind: "ok"; health: HealthResponse }
  | { kind: "down"; error: string };

const POLL_MS = 10_000;

export default function App() {
  const [state, setState] = useState<State>({ kind: "loading" });

  useEffect(() => {
    let controller = new AbortController();
    const check = () => {
      controller.abort();
      controller = new AbortController();
      getHealth({ signal: controller.signal, throwOnError: true })
        .then(({ data }) => setState({ kind: "ok", health: data }))
        .catch((e: unknown) => {
          if (e instanceof DOMException && e.name === "AbortError") return;
          setState({ kind: "down", error: apiErrorMessage(e) });
        });
    };
    check();
    const id = setInterval(check, POLL_MS);
    return () => {
      clearInterval(id);
      controller.abort();
    };
  }, []);

  return (
    <main className="min-h-screen bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
      <div className="mx-auto max-w-xl px-4 py-16">
        <h1 className="text-3xl font-semibold tracking-tight">dnd-app</h1>
        <p className="mt-2 text-slate-600 dark:text-slate-400">Server status</p>

        <section className="mt-8 rounded-xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center gap-3">
            <StatusDot state={state} />
            <span className="text-lg font-medium">
              {state.kind === "loading" && "Checking…"}
              {state.kind === "ok" && `Server ${state.health.status}`}
              {state.kind === "down" && "Server unreachable"}
            </span>
          </div>
          <dl className="mt-4 grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm text-slate-600 dark:text-slate-400">
            <dt>Endpoint</dt>
            <dd className="truncate font-mono">{apiUrl("/health")}</dd>
            {state.kind === "ok" && (
              <>
                <dt>Server time</dt>
                <dd className="font-mono">{new Date(state.health.time).toLocaleString()}</dd>
              </>
            )}
            {state.kind === "down" && (
              <>
                <dt>Error</dt>
                <dd className="font-mono text-red-600 dark:text-red-400">{state.error}</dd>
              </>
            )}
          </dl>
        </section>
      </div>
    </main>
  );
}

function StatusDot({ state }: { state: State }) {
  const color =
    state.kind === "ok" ? "bg-emerald-500" : state.kind === "down" ? "bg-red-500" : "bg-amber-400 animate-pulse";
  return <span aria-hidden className={`inline-block size-3 rounded-full ${color}`} />;
}
