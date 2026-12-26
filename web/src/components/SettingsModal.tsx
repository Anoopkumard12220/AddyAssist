import { useState } from "react";
import { Globe, Linkedin, ShieldCheck, X } from "lucide-react";
import { BrandMark } from "./BrandMark";
import type {
  AppSettings,
  LanguagePreference,
  PersonalityPreset,
  ProviderId,
  ThemeMode,
} from "../types";

interface Props {
  open: boolean;
  onClose: () => void;
  settings: AppSettings;
  onUpdateSettings: (next: AppSettings) => void;
}

export function SettingsModal({ open, onClose, settings, onUpdateSettings }: Props) {
  const [legal, setLegal] = useState<"none" | "privacy" | "terms">("none");
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4 backdrop-blur-sm">
      <div className="glass-panel flex max-h-[88vh] w-full max-w-lg flex-col overflow-hidden rounded-3xl">
        <div className="flex items-center justify-between border-b border-[var(--border-subtle)] px-5 py-4">
          <h2 className="text-base font-bold">Settings & About</h2>
          <button
            onClick={onClose}
            className="rounded-xl p-1.5 text-[var(--ink-muted)] hover:bg-[var(--surface-variant)]"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="space-y-6 overflow-y-auto p-5 text-sm">
          {/* Clean Consumer Modes — NO vendor names or env keys! */}
          <section className="space-y-2.5">
            <h3 className="font-mono text-[11px] uppercase tracking-wider text-[var(--ink-muted)]">
              Intelligence Mode
            </h3>
            <div className="grid grid-cols-2 gap-2.5">
              {(
                [
                  { id: "groq" as ProviderId, label: "Normal", desc: "Fast everyday intelligence" },
                  { id: "gemini" as ProviderId, label: "Pro", desc: "Deep reasoning & rich analysis" },
                ] as const
              ).map((m) => {
                const selected = settings.provider === m.id;
                return (
                  <button
                    key={m.id}
                    onClick={() => onUpdateSettings({ ...settings, provider: m.id })}
                    className={`rounded-2xl border p-3.5 text-left transition ${
                      selected
                        ? "border-transparent bg-gradient-to-br from-[#2563EB] to-[#4338CA] text-white shadow-lg"
                        : "border-[var(--border-subtle)] bg-[var(--surface-strong)] hover:border-[var(--primary)]"
                    }`}
                  >
                    <p className="font-bold">{m.label}</p>
                    <p className={`mt-0.5 text-xs ${selected ? "text-white/80" : "text-[var(--ink-muted)]"}`}>
                      {m.desc}
                    </p>
                  </button>
                );
              })}
            </div>
          </section>

          {/* Preferences */}
          <section className="space-y-3">
            <h3 className="font-mono text-[11px] uppercase tracking-wider text-[var(--ink-muted)]">
              Preferences
            </h3>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <label className="space-y-1">
                <span className="text-xs text-[var(--ink-muted)]">Assistant Name</span>
                <input
                  value={settings.assistantName}
                  onChange={(e) =>
                    onUpdateSettings({ ...settings, assistantName: e.target.value.slice(0, 40) })
                  }
                  className="w-full rounded-xl border border-[var(--border-subtle)] bg-[var(--surface-strong)] px-3 py-2 text-sm outline-none focus:border-[var(--primary)]"
                />
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[var(--ink-muted)]">Theme</span>
                <select
                  value={settings.theme}
                  onChange={(e) => onUpdateSettings({ ...settings, theme: e.target.value as ThemeMode })}
                  className="w-full rounded-xl border border-[var(--border-subtle)] bg-[var(--surface-strong)] px-3 py-2 text-sm outline-none"
                >
                  <option value="LIGHT">Light (Liquid Pearl)</option>
                  <option value="DARK">Dark (Obsidian Glass)</option>
                  <option value="SYSTEM">System</option>
                </select>
              </label>
              <label className="space-y-1">
                <span className="text-xs text-[var(--ink-muted)]">Tone</span>
                <select
                  value={settings.personality}
                  onChange={(e) =>
                    onUpdateSettings({ ...settings, personality: e.target.value as PersonalityPreset })
                  }
                  className="w-full rounded-xl border border-[var(--border-subtle)] bg-[var(--surface-strong)] px-3 py-2 text-sm outline-none"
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
                  className="w-full rounded-xl border border-[var(--border-subtle)] bg-[var(--surface-strong)] px-3 py-2 text-sm outline-none"
                >
                  <option value="AUTO">Auto (English / Hindi / Hinglish)</option>
                  <option value="ENGLISH">English</option>
                  <option value="HINDI">Hindi</option>
                  <option value="HINGLISH">Hinglish</option>
                </select>
              </label>
            </div>
            <label className="flex items-center justify-between rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface-strong)] p-3">
              <div>
                <p className="font-semibold text-sm">Real-time world knowledge</p>
                <p className="text-xs text-[var(--ink-muted)]">
                  Enrich answers with live weather, rates, news & facts.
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

          {/* About & Developer Credits (Clickable Icons Only — NO raw URL text!) */}
          <section className="space-y-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface-strong)] p-4">
            <div className="flex items-center gap-3">
              <BrandMark size={44} />
              <div className="flex-1">
                <p className="font-bold">AddyAssist v2.0</p>
                <p className="text-xs text-[var(--ink-muted)]">Designed & built by Anoop Dubey</p>
              </div>
              <div className="flex items-center gap-2">
                <a
                  href="https://anoopdubey.vercel.app"
                  target="_blank"
                  rel="noopener noreferrer"
                  title="Portfolio"
                  aria-label="Developer Portfolio"
                  className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-[#2563EB] to-[#4338CA] text-white shadow hover:opacity-90"
                >
                  <Globe className="h-4 w-4" />
                </a>
                <a
                  href="https://www.linkedin.com/in/anoop-dubey-4a52a5380"
                  target="_blank"
                  rel="noopener noreferrer"
                  title="LinkedIn"
                  aria-label="Developer LinkedIn"
                  className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#0A66C2] text-white shadow hover:opacity-90"
                >
                  <Linkedin className="h-4 w-4" />
                </a>
              </div>
            </div>
            <div className="flex gap-3 border-t border-[var(--border-subtle)] pt-3 text-xs">
              <button
                onClick={() => setLegal(legal === "privacy" ? "none" : "privacy")}
                className="inline-flex items-center gap-1 font-medium text-[var(--primary)] hover:underline"
              >
                <ShieldCheck className="h-3.5 w-3.5" /> Privacy Policy
              </button>
              <button
                onClick={() => setLegal(legal === "terms" ? "none" : "terms")}
                className="font-medium text-[var(--primary)] hover:underline"
              >
                Terms of Use
              </button>
            </div>
            {legal === "privacy" && (
              <p className="text-xs leading-relaxed text-[var(--ink-muted)]">
                Your chats, tasks, and memories are stored locally in your browser. Zero ads or tracking SDKs. Microphone access is used only during active voice calls.
              </p>
            )}
            {legal === "terms" && (
              <p className="text-xs leading-relaxed text-[var(--ink-muted)]">
                AddyAssist provides informational AI assistance. It does not substitute medical, legal, or financial advice. Avoid sharing passwords or OTPs.
              </p>
            )}
          </section>
        </div>
      </div>
    </div>
  );
}
