import { useEffect, useState } from "react";
import {
  BookOpen,
  Calendar,
  CloudSun,
  Coins,
  ExternalLink,
  Globe,
  Lightbulb,
  Loader2,
  Newspaper,
  Repeat,
  Search,
  Sparkles,
} from "lucide-react";
import { apiClient } from "../lib/apiClient";
import type { PublicToolMeta, PublicToolResult } from "../types";

const ICONS: Record<string, typeof CloudSun> = {
  weather: CloudSun,
  wikipedia: Search,
  dictionary: BookOpen,
  exchange_rate: Repeat,
  hacker_news: Newspaper,
  crypto: Coins,
  country: Globe,
  holidays: Calendar,
  books: BookOpen,
  advice: Lightbulb,
};

export function LiveHubView({
  onAskAbout,
}: {
  onAskAbout: (prompt: string) => void;
}) {
  const [tools, setTools] = useState<PublicToolMeta[]>([]);
  const [selectedId, setSelectedId] = useState("weather");
  const [query, setQuery] = useState("New Delhi");
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<PublicToolResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiClient
      .listTools()
      .then((list) => setTools(list))
      .catch((err) => setError(err instanceof Error ? err.message : "Failed to load tools."));
  }, []);

  const activeTool = tools.find((t) => t.id === selectedId);

  const runSelected = async (toolId = selectedId, q = query) => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiClient.runTool(toolId, q);
      setResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Live API request failed.");
      setResult(null);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="mx-auto w-full max-w-4xl space-y-6 p-4 md:p-8">
      <div>
        <span className="inline-flex items-center gap-1.5 rounded-full border border-[var(--border)] bg-[var(--surface-variant)] px-3 py-1 text-xs font-medium text-[var(--ink-muted)]">
          10 Keyless Public APIs · Zero API Key Required
        </span>
        <h2 className="mt-3 text-2xl font-semibold tracking-tight">Live Knowledge Hub</h2>
        <p className="mt-1 text-sm text-[var(--ink-muted)]">
          Real-time weather, currency, tech news, Wikipedia, dictionary, crypto, countries, holidays, and books — proxied safely through your Vercel backend.
        </p>
      </div>

      <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 md:grid-cols-5">
        {tools.map((t) => {
          const Icon = ICONS[t.id] ?? Sparkles;
          const active = t.id === selectedId;
          return (
            <button
              key={t.id}
              onClick={() => {
                setSelectedId(t.id);
                setQuery(t.exampleQuery);
                setResult(null);
                setError(null);
              }}
              className={`flex flex-col items-start gap-1.5 rounded-2xl border p-3 text-left transition ${
                active
                  ? "border-[var(--primary)] bg-[var(--primary-soft)] text-[var(--primary-soft-ink)]"
                  : "border-[var(--border-subtle)] bg-[var(--surface)] hover:border-[var(--border)]"
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" />
              <span className="text-xs font-medium leading-tight">{t.name}</span>
            </button>
          );
        })}
      </div>

      <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface)] p-5">
        {activeTool && (
          <div className="mb-4">
            <h3 className="text-base font-semibold">{activeTool.name}</h3>
            <p className="text-xs text-[var(--ink-muted)]">
              {activeTool.provider} · {activeTool.description}
            </p>
          </div>
        )}

        <form
          onSubmit={(e) => {
            e.preventDefault();
            void runSelected();
          }}
          className="flex flex-col gap-2.5 sm:flex-row"
        >
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={activeTool?.exampleQuery ?? "Enter query..."}
            className="flex-1 rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3.5 py-2.5 text-sm outline-none focus:border-[var(--primary)]"
          />
          <button
            type="submit"
            disabled={loading}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-[var(--primary)] px-5 py-2.5 text-sm font-medium text-[var(--on-primary)] transition hover:opacity-90 disabled:opacity-50"
          >
            {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <Search className="h-4 w-4" />}
            Fetch Live
          </button>
        </form>

        {error && (
          <div className="mt-4 rounded-xl border border-[var(--danger)]/30 bg-[var(--danger)]/10 p-3 text-sm text-[var(--danger)]">
            {error}
          </div>
        )}

        {result && (
          <div className="mt-5 space-y-3 rounded-xl border border-[var(--border)] bg-[var(--bg)] p-4">
            <div className="flex flex-wrap items-start justify-between gap-2">
              <div>
                <h4 className="font-semibold">{result.title}</h4>
                <p className="text-xs text-[var(--ink-muted)]">
                  Source: {result.source} · Fetched {new Date(result.fetchedAt).toLocaleTimeString()}
                </p>
              </div>
              <a
                href={result.sourceUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1 text-xs font-medium text-[var(--primary)] hover:underline"
              >
                Open source <ExternalLink className="h-3 w-3" />
              </a>
            </div>
            <p className="whitespace-pre-line text-sm leading-relaxed">{result.summary}</p>
            <button
              onClick={() =>
                onAskAbout(
                  `Using this live data from ${result.source} (${result.title}):\n${result.summary}\n\nGive me a clear, helpful takeaway.`
                )
              }
              className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-1.5 text-xs font-medium hover:border-[var(--primary)] hover:text-[var(--primary)]"
            >
              <Sparkles className="h-3.5 w-3.5" /> Ask Addy about this
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
