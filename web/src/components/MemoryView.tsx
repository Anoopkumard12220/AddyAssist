import { useState } from "react";
import { Pin, Plus, Search, Trash2 } from "lucide-react";
import { createId } from "../lib/storage";
import type { MemoryCategory, MemoryItem } from "../types";

const CATEGORIES: MemoryCategory[] = ["PREFERENCE", "PROFILE", "PROJECT", "FACT", "CONSTRAINT"];

export function MemoryView({
  memories,
  onChange,
}: {
  memories: MemoryItem[];
  onChange: (next: MemoryItem[]) => void;
}) {
  const [content, setContent] = useState("");
  const [category, setCategory] = useState<MemoryCategory>("PREFERENCE");
  const [search, setSearch] = useState("");

  const add = () => {
    const clean = content.trim();
    if (!clean) return;
    const item: MemoryItem = {
      id: createId("mem"),
      content: clean.slice(0, 300),
      category,
      pinned: false,
      updatedAt: Date.now(),
    };
    onChange([item, ...memories]);
    setContent("");
  };

  const togglePin = (id: string) => {
    onChange(memories.map((m) => (m.id === id ? { ...m, pinned: !m.pinned } : m)));
  };

  const remove = (id: string) => {
    onChange(memories.filter((m) => m.id !== id));
  };

  const filtered = memories
    .filter((m) => m.content.toLowerCase().includes(search.toLowerCase()) || m.category.toLowerCase().includes(search.toLowerCase()))
    .sort((a, b) => Number(b.pinned) - Number(a.pinned) || b.updatedAt - a.updatedAt);

  return (
    <div className="mx-auto w-full max-w-3xl space-y-6 p-4 md:p-8">
      <div>
        <h2 className="text-2xl font-semibold tracking-tight">Approved Memory</h2>
        <p className="mt-1 text-sm text-[var(--ink-muted)]">
          Strictly separated from chat history. Only memories you save here are sent as context to Groq or Gemini. Never store passwords or API keys here.
        </p>
      </div>

      <div className="space-y-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface)] p-4">
        <textarea
          rows={2}
          value={content}
          onChange={(e) => setContent(e.target.value)}
          placeholder="Example: I prefer Hinglish explanations and concise Kotlin examples."
          className="w-full resize-none rounded-xl border border-[var(--border)] bg-[var(--bg)] p-3 text-sm outline-none focus:border-[var(--primary)]"
        />
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap gap-1.5">
            {CATEGORIES.map((c) => (
              <button
                key={c}
                onClick={() => setCategory(c)}
                className={`rounded-full px-2.5 py-1 text-[11px] font-medium transition ${
                  category === c
                    ? "bg-[var(--primary-soft)] text-[var(--primary-soft-ink)]"
                    : "border border-[var(--border)] text-[var(--ink-muted)]"
                }`}
              >
                {c}
              </button>
            ))}
          </div>
          <button
            onClick={add}
            disabled={!content.trim()}
            className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--primary)] px-4 py-2 text-sm font-medium text-[var(--on-primary)] disabled:opacity-50"
          >
            <Plus className="h-4 w-4" /> Save Memory
          </button>
        </div>
      </div>

      <div className="flex items-center gap-2 rounded-xl border border-[var(--border)] bg-[var(--surface)] px-3 py-2">
        <Search className="h-4 w-4 text-[var(--ink-muted)]" />
        <input
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search memories..."
          className="flex-1 bg-transparent text-sm outline-none"
        />
      </div>

      {filtered.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[var(--border)] p-10 text-center text-sm text-[var(--ink-muted)]">
          No approved memories saved yet.
        </div>
      ) : (
        <div className="space-y-2.5">
          {filtered.map((m) => (
            <div
              key={m.id}
              className="flex items-start gap-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface)] p-4"
            >
              <div className="min-w-0 flex-1">
                <p className="text-sm leading-relaxed">{m.content}</p>
                <span className="mt-2 inline-block rounded-full border border-[var(--border)] bg-[var(--bg)] px-2 py-0.5 text-[10px] font-mono text-[var(--ink-muted)]">
                  {m.category}
                </span>
              </div>
              <button
                onClick={() => togglePin(m.id)}
                className={`rounded-lg p-1.5 ${m.pinned ? "text-[var(--primary)] bg-[var(--primary-soft)]" : "text-[var(--ink-muted)] hover:bg-[var(--surface-variant)]"}`}
                aria-label="Pin memory"
              >
                <Pin className="h-4 w-4" />
              </button>
              <button
                onClick={() => remove(m.id)}
                className="rounded-lg p-1.5 text-[var(--ink-muted)] hover:bg-[var(--danger)]/10 hover:text-[var(--danger)]"
                aria-label="Delete memory"
              >
                <Trash2 className="h-4 w-4" />
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
