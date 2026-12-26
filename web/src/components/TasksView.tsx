import { useState } from "react";
import { CheckCircle2, Circle, Loader2, Plus, Sparkles, Trash2 } from "lucide-react";
import { apiClient } from "../lib/apiClient";
import { createId } from "../lib/storage";
import type { ProviderId, TaskItem, TaskPriority } from "../types";

export function TasksView({
  tasks,
  onChange,
  provider,
}: {
  tasks: TaskItem[];
  onChange: (next: TaskItem[]) => void;
  provider: ProviderId;
}) {
  const [input, setInput] = useState("");
  const [filter, setFilter] = useState<"open" | "all" | "done">("open");
  const [loading, setLoading] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const addSmartTask = async (useAi: boolean) => {
    const clean = input.trim();
    if (!clean) return;
    setLoading(true);
    setNotice(null);
    try {
      const res = await apiClient.extractTask(clean, provider, useAi);
      const item: TaskItem = {
        id: createId("task"),
        title: res.task.title,
        priority: res.task.priority,
        category: res.task.category,
        dueIso: res.task.dueIso,
        completed: false,
        createdAt: Date.now(),
      };
      onChange([item, ...tasks]);
      setInput("");
      if (res.notice) setNotice(`Saved using local smart parser (${res.notice})`);
      else setNotice(`Added (${res.mode} mode · ${item.category} · ${item.priority}).`);
    } catch {
      const fallback: TaskItem = {
        id: createId("task"),
        title: clean,
        priority: "NORMAL",
        category: "GENERAL",
        dueIso: null,
        completed: false,
        createdAt: Date.now(),
      };
      onChange([fallback, ...tasks]);
      setInput("");
      setNotice("Saved locally (backend unreachable).");
    } finally {
      setLoading(false);
    }
  };

  const toggle = (id: string) => {
    onChange(tasks.map((t) => (t.id === id ? { ...t, completed: !t.completed } : t)));
  };

  const remove = (id: string) => {
    onChange(tasks.filter((t) => t.id !== id));
  };

  const visible = tasks.filter((t) =>
    filter === "open" ? !t.completed : filter === "done" ? t.completed : true
  );

  const priorityClass: Record<TaskPriority, string> = {
    URGENT: "bg-red-500/15 text-[var(--danger)] border-red-500/30",
    HIGH: "bg-amber-500/15 text-[var(--warning)] border-amber-500/30",
    NORMAL: "bg-[var(--surface-variant)] text-[var(--ink-muted)] border-[var(--border)]",
    LOW: "bg-[var(--surface-variant)] text-[var(--ink-muted)] border-[var(--border-subtle)]",
  };

  return (
    <div className="mx-auto w-full max-w-3xl space-y-6 p-4 md:p-8">
      <div>
        <h2 className="text-2xl font-semibold tracking-tight">Tasks & Reminders</h2>
        <p className="mt-1 text-sm text-[var(--ink-muted)]">
          Type naturally in English or Hinglish (e.g., “Remind me tomorrow at 10 AM to review cybersecurity research”).
        </p>
      </div>

      <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface)] p-4">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void addSmartTask(false);
          }}
          className="flex flex-col gap-2.5 sm:flex-row"
        >
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Add task or reminder..."
            className="flex-1 rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3.5 py-2.5 text-sm outline-none focus:border-[var(--primary)]"
          />
          <div className="flex gap-2">
            <button
              type="submit"
              disabled={loading || !input.trim()}
              className="inline-flex flex-1 sm:flex-none items-center justify-center gap-1.5 rounded-xl bg-[var(--primary)] px-4 py-2.5 text-sm font-medium text-[var(--on-primary)] disabled:opacity-50"
            >
              {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <Plus className="h-4 w-4" />}
              Add
            </button>
            <button
              type="button"
              disabled={loading || !input.trim()}
              onClick={() => void addSmartTask(true)}
              title="Extract using active AI provider"
              className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--border)] bg-[var(--surface-variant)] px-3 py-2.5 text-xs font-medium hover:border-[var(--primary)] disabled:opacity-50"
            >
              <Sparkles className="h-3.5 w-3.5 text-[var(--primary)]" /> AI Parse
            </button>
          </div>
        </form>
        {notice && <p className="mt-2.5 text-xs text-[var(--ink-muted)]">{notice}</p>}
      </div>

      <div className="flex gap-2">
        {(["open", "all", "done"] as const).map((f) => (
          <button
            key={f}
            onClick={() => setFilter(f)}
            className={`rounded-full px-3.5 py-1 text-xs font-medium capitalize transition ${
              filter === f
                ? "bg-[var(--primary-soft)] text-[var(--primary-soft-ink)]"
                : "border border-[var(--border)] text-[var(--ink-muted)]"
            }`}
          >
            {f}
          </button>
        ))}
      </div>

      {visible.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[var(--border)] p-10 text-center text-sm text-[var(--ink-muted)]">
          No tasks in this view.
        </div>
      ) : (
        <div className="space-y-2.5">
          {visible.map((t) => (
            <div
              key={t.id}
              className="flex items-start gap-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface)] p-4"
            >
              <button onClick={() => toggle(t.id)} className="mt-0.5 text-[var(--primary)]">
                {t.completed ? <CheckCircle2 className="h-5 w-5" /> : <Circle className="h-5 w-5 text-[var(--ink-muted)]" />}
              </button>
              <div className="min-w-0 flex-1">
                <p className={`text-sm font-medium ${t.completed ? "line-through text-[var(--ink-muted)]" : ""}`}>
                  {t.title}
                </p>
                <div className="mt-1.5 flex flex-wrap items-center gap-1.5 text-[11px]">
                  <span className={`rounded-full border px-2 py-0.5 font-medium ${priorityClass[t.priority]}`}>
                    {t.priority}
                  </span>
                  <span className="rounded-full border border-[var(--border-subtle)] bg-[var(--bg)] px-2 py-0.5 text-[var(--ink-muted)]">
                    {t.category}
                  </span>
                  {t.dueIso && (
                    <span className="text-[var(--ink-muted)]">
                      Due: {new Date(t.dueIso).toLocaleString()}
                    </span>
                  )}
                </div>
              </div>
              <button
                onClick={() => remove(t.id)}
                className="rounded-lg p-1.5 text-[var(--ink-muted)] hover:bg-[var(--danger)]/10 hover:text-[var(--danger)]"
                aria-label="Delete task"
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
