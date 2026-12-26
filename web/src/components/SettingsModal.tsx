import { useState } from "react";
import { CheckCircle2, Loader2, LogOut, ShieldCheck, X, XCircle } from "lucide-react";
import { apiClient } from "../lib/apiClient";
import type {
  AppSettings,
  HealthResponse,
  LanguagePreference,
  PersonalityPreset,
  ProviderId,
  ProviderInfo,
  ThemeMode,
} from "../types";

interface Props {
  open: boolean;
  onClose: () => void;
  settings: AppSettings;
  onUpdateSettings: (next: AppSettings) => void;
  providers: ProviderInfo[];
  health: HealthResponse | null;
  authenticated: boolean;
  authRequired: boolean;
  onAuthChanged: () => void;
}

export function SettingsModal({
  open,
  onClose,
  settings,
  onUpdateSettings,
  providers,
  health,
  authenticated,
  authRequired,
  onAuthChanged,
}: Props) {
  const [testing, setTesting] = useState<ProviderId | null>(null);
  const [testResult, setTestResult] = useState<Record<string, { ok: boolean; message: string; latencyMs: number }>>({});
  const [tokenInput, setTokenInput] = useState("");
  const [authMsg, setAuthMsg] = useState<string | null>(null);

  if (!open) return null;

  const runTest = async (id: ProviderId) => {
    setTesting(id);
    try {
      const res = await apiClient.testProvider(id);
      setTestResult((prev) => ({
        ...prev,
        [id]: { ok: res.ok, message: res.message, latencyMs: res.latencyMs },
      }));
    } catch (err) {
      setTestResult((prev) => ({
        ...prev,
        [id]: {
          ok: false,
          message: err instanceof Error ? err.message : "Test failed",
          latencyMs: 0,
        },
      }));
    } finally {
      setTesting(null);
    }
  };

  const submitToken = async (e: React.FormEvent) => {
    e.preventDefault();
    setAuthMsg(null);
    try {
      await apiClient.signIn(tokenInput.trim());
      setTokenInput("");
      setAuthMsg("Signed in via HttpOnly session cookie.");
      onAuthChanged();
    } catch (err) {
      setAuthMsg(err instanceof Error ? err.message : "Sign-in failed.");
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]">
      <div className="flex max-h-[88vh] w-full max-w-xl flex-col overflow-hidden rounded-2xl border border-[var(--border)] bg-[var(--surface)] shadow-xl">
        <div className="flex items-center justify-between border-b border-[var(--border-subtle)] px-5 py-4">
          <h2 className="text-base font-semibold">Settings & AI Providers</h2>
          <button
            onClick={onClose}
            className="rounded-lg p-1 text-[var(--ink-muted)] hover:bg-[var(--surface-variant)]"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="space-y-6 overflow-y-auto p-5 text-sm">
          {/* Provider Switcher + Test */}
          <section className="space-y-2.5">
            <h3 className="font-mono text-[11px] uppercase tracking-wider text-[var(--ink-muted)]">
              AI Provider (Keys stored only on Vercel)
            </h3>
            <div className="space-y-2.5">
              {(["groq", "gemini"] as ProviderId[]).map((id) => {
                const info = providers.find((p) => p.id === id);
                const selected = settings.provider === id;
                const result = testResult[id];
                return (
                  <div
                    key={id}
                    className={`rounded-xl border p-3.5 ${
                      selected ? "border-[var(--primary)] bg-[var(--primary-soft)]/35" : "border-[var(--border)]"
                    }`}
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <button
                        onClick={() => onUpdateSettings({ ...settings, provider: id })}
                        className="text-left"
                      >
                        <div className="flex items-center gap-2">
                          <span
                            className={`h-2 w-2 rounded-full ${
                              info?.configured ? "bg-[var(--success)]" : "bg-[var(--warning)]"
                            }`}
                          />
                          <span className="font-semibold">{info?.displayName ?? id.toUpperCase()}</span>
                          {selected && (
                            <span className="rounded-full bg-[var(--primary)] px-2 py-0.5 text-[10px] font-medium text-[var(--on-primary)]">
                              Active
                            </span>
                          )}
                        </div>
                        <p className="mt-0.5 font-mono text-[11px] text-[var(--ink-muted)]">
                          Model: {info?.activeModel ?? "—"} · {info?.configured ? "Key configured" : "Key missing in Vercel"}
                        </p>
                      </button>

                      <button
                        onClick={() => void runTest(id)}
                        disabled={testing === id}
                        className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-1.5 text-xs font-medium hover:border-[var(--primary)] disabled:opacity-50"
                      >
                        {testing === id && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                        Test Connection
                      </button>
                    </div>
                    {result && (
                      <div
                        className={`mt-2.5 flex items-start gap-2 rounded-lg p-2 text-xs ${
                          result.ok ? "bg-emerald-500/10 text-[var(--success)]" : "bg-red-500/10 text-[var(--danger)]"
                        }`}
                      >
                        {result.ok ? <CheckCircle2 className="h-4 w-4 shrink-0" /> : <XCircle className="h-4 w-4 shrink-0" />}
                        <span>
                          {result.message}
                          {result.latencyMs > 0 ? ` (${result.latencyMs}ms)` : ""}
                        </span>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
            <p className="text-xs text-[var(--ink-muted)]">
              AddyAssist never silently switches providers if a request fails.
            </p>
          </section>

          {/* Identity & Behavior */}
          <section className="space-y-3">
            <h3 className="font-mono text-[11px] uppercase tracking-wider text-[var(--ink-muted)]">
              Assistant Personality
            </h3>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <label className="space-y-1">
                <span className="text-xs text-[var(--ink-muted)]">Name</span>
                <input
                  value={settings.assistantName}
                  onChange={(e) =>
                    onUpdateSettings({ ...settings, assistantName: e.target.value.slice(0, 40) })
                  }
                  className="w-full rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3 py-2 text-sm outline-none focus:border-[var(--primary)]"
                />
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[var(--ink-muted)]">Theme</span>
                <select
                  value={settings.theme}
                  onChange={(e) => onUpdateSettings({ ...settings, theme: e.target.value as ThemeMode })}
                  className="w-full rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3 py-2 text-sm outline-none"
                >
                  <option value="SYSTEM">System</option>
                  <option value="LIGHT">Light</option>
                  <option value="DARK">Dark</option>
                </select>
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[var(--ink-muted)]">Tone Preset</span>
                <select
                  value={settings.personality}
                  onChange={(e) =>
                    onUpdateSettings({ ...settings, personality: e.target.value as PersonalityPreset })
                  }
                  className="w-full rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3 py-2 text-sm outline-none"
                >
                  <option value="BALANCED">Balanced</option>
                  <option value="CONCISE">Direct & Concise</option>
                  <option value="MENTOR">Mentor</option>
                  <option value="WARM">Warm Companion</option>
                </select>
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[var(--ink-muted)]">Language</span>
                <select
                  value={settings.language}
                  onChange={(e) =>
                    onUpdateSettings({ ...settings, language: e.target.value as LanguagePreference })
                  }
                  className="w-full rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3 py-2 text-sm outline-none"
                >
                  <option value="AUTO">Auto (English/Hindi/Hinglish)</option>
                  <option value="ENGLISH">English</option>
                  <option value="HINDI">Hindi (Devanagari)</option>
                  <option value="HINGLISH">Hinglish</option>
                </select>
              </label>
            </div>
            <label className="flex items-center justify-between rounded-xl border border-[var(--border)] p-3">
              <div>
                <p className="font-medium text-sm">Auto public-API grounding</p>
                <p className="text-xs text-[var(--ink-muted)]">
                  Automatically fetch weather, FX rates, crypto, Wikipedia, dictionary & news when relevant.
                </p>
              </div>
              <input
                type="checkbox"
                checked={settings.enablePublicTools}
                onChange={(e) =>
                  onUpdateSettings({ ...settings, enablePublicTools: e.target.checked })
                }
                className="h-4 w-4 accent-[var(--primary)]"
              />
            </label>
          </section>

          {/* Session Authentication */}
          <section className="space-y-2.5">
            <h3 className="flex items-center gap-1.5 font-mono text-[11px] uppercase tracking-wider text-[var(--ink-muted)]">
              <ShieldCheck className="h-3.5 w-3.5" /> Access Control
            </h3>
            {authRequired ? (
              authenticated ? (
                <div className="flex items-center justify-between rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-3">
                  <span className="text-xs text-[var(--success)]">Signed in via secure HttpOnly cookie.</span>
                  <button
                    onClick={() => void apiClient.signOut().then(onAuthChanged)}
                    className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-2.5 py-1 text-xs"
                  >
                    <LogOut className="h-3.5 w-3.5" /> Sign Out
                  </button>
                </div>
              ) : (
                <form onSubmit={(e) => void submitToken(e)} className="flex gap-2">
                  <input
                    type="password"
                    value={tokenInput}
                    onChange={(e) => setTokenInput(e.target.value)}
                    placeholder="Enter ADDYASSIST_ACCESS_TOKEN"
                    className="flex-1 rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3 py-2 text-sm outline-none"
                  />
                  <button
                    type="submit"
                    className="rounded-xl bg-[var(--primary)] px-4 py-2 text-xs font-medium text-[var(--on-primary)]"
                  >
                    Unlock
                  </button>
                </form>
              )
            ) : (
              <p className="rounded-xl border border-amber-500/30 bg-amber-500/10 p-3 text-xs text-[var(--warning)]">
                Open preview mode: set <code className="font-mono">ADDYASSIST_ACCESS_TOKEN</code> in Vercel to lock down AI endpoints before public production use.
              </p>
            )}
            {authMsg && <p className="text-xs text-[var(--ink-muted)]">{authMsg}</p>}
          </section>

          {/* Backend Health */}
          {health && (
            <section className="rounded-xl border border-[var(--border-subtle)] bg-[var(--bg)] p-3 text-xs text-[var(--ink-muted)] space-y-1">
              <p className="font-medium text-[var(--ink)]">Backend Status</p>
              <p>
                Service: {health.service} v{health.version} ({health.runtime})
              </p>
              <p>
                Shared prompt sections loaded: {health.promptSectionsLoaded} · Public tools: {health.publicToolsAvailable}
              </p>
            </section>
          )}
        </div>
      </div>
    </div>
  );
}
