import { useEffect, useRef, useState } from "react";
import {
  AlertTriangle,
  Brain,
  Check,
  CheckSquare,
  Compass,
  Copy,
  Edit3,
  ExternalLink,
  Menu,
  MessageSquare,
  Mic,
  Plus,
  RefreshCw,
  Send,
  Settings,
  Square,
  Trash2,
  X,
} from "lucide-react";
import { BrandMark } from "./components/BrandMark";
import { LiveHubView } from "./components/LiveHubView";
import { MarkdownView } from "./components/MarkdownView";
import { MemoryView } from "./components/MemoryView";
import { SettingsModal } from "./components/SettingsModal";
import { TasksView } from "./components/TasksView";
import { VoiceOverlay } from "./components/VoiceOverlay";
import { apiClient, ApiError } from "./lib/apiClient";
import { createId, storage } from "./lib/storage";
import type {
  AppSettings,
  ChatMessage,
  Conversation,
  HealthResponse,
  LiveSourceRef,
  MemoryItem,
  ProviderId,
  ProviderInfo,
  TaskItem,
} from "./types";

type ActiveTab = "chat" | "live" | "tasks" | "memory";

const STARTER_PROMPTS = [
  "Weather in New Delhi right now",
  "Convert 100 USD to INR",
  "Top tech stories on Hacker News",
  "Explain Zero Trust in Hinglish",
];

export default function App() {
  const [settings, setSettings] = useState<AppSettings>(() => storage.loadSettings());
  const [conversations, setConversations] = useState<Conversation[]>(() => storage.loadConversations());
  const [activeConvId, setActiveConvId] = useState<string | null>(() => {
    const existing = storage.loadConversations();
    return existing[0]?.id ?? null;
  });
  const [memories, setMemories] = useState<MemoryItem[]>(() => storage.loadMemories());
  const [tasks, setTasks] = useState<TaskItem[]>(() => storage.loadTasks());

  const [tab, setTab] = useState<ActiveTab>("chat");
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [voiceOpen, setVoiceOpen] = useState(false);

  const [input, setInput] = useState("");
  const [isStreaming, setIsStreaming] = useState(false);
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingTitle, setEditingTitle] = useState("");

  const [health, setHealth] = useState<HealthResponse | null>(null);
  const [providers, setProviders] = useState<ProviderInfo[]>([]);
  const [authRequired, setAuthRequired] = useState(false);
  const [authenticated, setAuthenticated] = useState(true);
  const [backendOffline, setBackendOffline] = useState(false);

  const abortRef = useRef<AbortController | null>(null);
  const scrollEndRef = useRef<HTMLDivElement | null>(null);

  // Sync theme class
  useEffect(() => {
    const root = document.documentElement;
    const prefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
    const useDark =
      settings.theme === "DARK" || (settings.theme === "SYSTEM" && prefersDark);
    root.classList.toggle("dark", useDark);
    storage.saveSettings(settings);
  }, [settings]);

  useEffect(() => storage.saveConversations(conversations), [conversations]);
  useEffect(() => storage.saveMemories(memories), [memories]);
  useEffect(() => storage.saveTasks(tasks), [tasks]);

  const refreshBackendStatus = async () => {
    try {
      const [h, p, a] = await Promise.all([
        apiClient.health(),
        apiClient.providers(),
        apiClient.authStatus(),
      ]);
      setHealth(h);
      setProviders(p.providers);
      setAuthRequired(a.authRequired);
      setAuthenticated(a.authenticated);
      setBackendOffline(false);
    } catch {
      setBackendOffline(true);
    }
  };

  useEffect(() => {
    void refreshBackendStatus();
  }, []);

  const activeConv = conversations.find((c) => c.id === activeConvId) ?? null;

  useEffect(() => {
    scrollEndRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [activeConv?.messages.length, isStreaming]);

  const createConversation = (firstPrompt?: string): Conversation => {
    const conv: Conversation = {
      id: createId("conv"),
      title: firstPrompt ? firstPrompt.slice(0, 42) : "New conversation",
      updatedAt: Date.now(),
      messages: [],
    };
    setConversations((prev) => [conv, ...prev]);
    setActiveConvId(conv.id);
    setTab("chat");
    setSidebarOpen(false);
    return conv;
  };

  const deleteConversation = (id: string) => {
    setConversations((prev) => {
      const next = prev.filter((c) => c.id !== id);
      if (activeConvId === id) setActiveConvId(next[0]?.id ?? null);
      return next;
    });
  };

  const clearActiveConversation = () => {
    if (!activeConvId) return;
    setConversations((prev) =>
      prev.map((c) => (c.id === activeConvId ? { ...c, messages: [], updatedAt: Date.now() } : c))
    );
  };

  const sendMessage = async (textOverride?: string, regenerateFromId?: string) => {
    const prompt = (textOverride ?? input).trim();
    if (!prompt || isStreaming) return;
    if (!textOverride) setInput("");

    let targetConv = activeConv;
    if (!targetConv) {
      targetConv = createConversation(prompt);
    }
    const convId = targetConv.id;

    let baseMessages = targetConv.messages;
    if (regenerateFromId) {
      const idx = baseMessages.findIndex((m) => m.id === regenerateFromId);
      if (idx >= 0) baseMessages = baseMessages.slice(0, idx);
    }

    const userMsg: ChatMessage = {
      id: createId("msg"),
      role: "user",
      content: prompt,
      createdAt: Date.now(),
      channel: "CHAT",
    };
    const assistantMsgId = createId("msg");
    const placeholder: ChatMessage = {
      id: assistantMsgId,
      role: "assistant",
      content: "",
      createdAt: Date.now(),
      provider: settings.provider,
      channel: "CHAT",
      isStreaming: true,
    };

    const nextHistory = regenerateFromId
      ? [...baseMessages, placeholder]
      : [...baseMessages, userMsg, placeholder];

    const historyForApi = (regenerateFromId ? baseMessages : [...baseMessages, userMsg])
      .filter((m) => !m.isError && m.content.trim().length > 0)
      .map((m) => ({ role: m.role, content: m.content }));

    setConversations((prev) =>
      prev.map((c) =>
        c.id === convId
          ? {
              ...c,
              title: c.messages.length === 0 ? prompt.slice(0, 42) : c.title,
              updatedAt: Date.now(),
              messages: nextHistory,
            }
          : c
      )
    );

    setIsStreaming(true);
    const controller = new AbortController();
    abortRef.current = controller;

    let liveSources: LiveSourceRef[] = [];

    try {
      await apiClient.streamChat({
        provider: settings.provider,
        messages: historyForApi,
        settings,
        memories,
        tasks,
        signal: controller.signal,
        onMeta: (meta) => {
          liveSources = meta.liveSources;
          setConversations((prev) =>
            prev.map((c) =>
              c.id === convId
                ? {
                    ...c,
                    messages: c.messages.map((m) =>
                      m.id === assistantMsgId
                        ? { ...m, provider: meta.provider, model: meta.model, liveSources }
                        : m
                    ),
                  }
                : c
            )
          );
        },
        onDelta: (delta) => {
          setConversations((prev) =>
            prev.map((c) =>
              c.id === convId
                ? {
                    ...c,
                    messages: c.messages.map((m) =>
                      m.id === assistantMsgId ? { ...m, content: m.content + delta } : m
                    ),
                  }
                : c
            )
          );
        },
        onDone: (info) => {
          setConversations((prev) =>
            prev.map((c) =>
              c.id === convId
                ? {
                    ...c,
                    updatedAt: Date.now(),
                    messages: c.messages.map((m) =>
                      m.id === assistantMsgId
                        ? {
                            ...m,
                            content: info.text || m.content,
                            provider: info.provider,
                            model: info.model,
                            liveSources,
                            isStreaming: false,
                          }
                        : m
                    ),
                  }
                : c
            )
          );
        },
      });
    } catch (err) {
      if ((err as Error).name === "AbortError") {
        setConversations((prev) =>
          prev.map((c) =>
            c.id === convId
              ? {
                  ...c,
                  messages: c.messages.map((m) =>
                    m.id === assistantMsgId
                      ? { ...m, isStreaming: false, content: m.content || "Generation stopped." }
                      : m
                  ),
                }
              : c
          )
        );
      } else {
        const message =
          err instanceof ApiError
            ? err.message
            : "Could not reach backend API. Verify Vercel deployment or local dev server.";
        setConversations((prev) =>
          prev.map((c) =>
            c.id === convId
              ? {
                  ...c,
                  messages: c.messages.map((m) =>
                    m.id === assistantMsgId
                      ? { ...m, content: message, isError: true, isStreaming: false }
                      : m
                  ),
                }
              : c
          )
        );
        if (err instanceof ApiError && err.status === 401) {
          setSettingsOpen(true);
        }
      }
    } finally {
      setIsStreaming(false);
      abortRef.current = null;
    }
  };

  const regenerateMessage = (assistantMsg: ChatMessage) => {
    if (!activeConv) return;
    const idx = activeConv.messages.findIndex((m) => m.id === assistantMsg.id);
    if (idx <= 0) return;
    const prevUser = [...activeConv.messages.slice(0, idx)].reverse().find((m) => m.role === "user");
    if (!prevUser) return;
    void sendMessage(prevUser.content, assistantMsg.id);
  };

  const appendVoiceTurn = (
    userText: string,
    assistantText: string,
    provider: ProviderId,
    model: string
  ) => {
    const conv = activeConv ?? createConversation(userText);
    const now = Date.now();
    const u: ChatMessage = {
      id: createId("msg"),
      role: "user",
      content: userText,
      createdAt: now,
      channel: "VOICE",
    };
    const a: ChatMessage = {
      id: createId("msg"),
      role: "assistant",
      content: assistantText,
      createdAt: now + 1,
      provider,
      model,
      channel: "VOICE",
    };
    setConversations((prev) =>
      prev.map((c) =>
        c.id === conv.id
          ? {
              ...c,
              title: c.messages.length === 0 ? userText.slice(0, 42) : c.title,
              updatedAt: now + 1,
              messages: [...c.messages, u, a],
            }
          : c
      )
    );
  };

  const activeProviderInfo = providers.find((p) => p.id === settings.provider);

  const navItems: Array<{ id: ActiveTab; label: string; icon: typeof MessageSquare }> = [
    { id: "chat", label: "Chat", icon: MessageSquare },
    { id: "live", label: "Live Hub", icon: Compass },
    { id: "tasks", label: "Tasks", icon: CheckSquare },
    { id: "memory", label: "Memory", icon: Brain },
  ];

  return (
    <div className="flex h-full overflow-hidden bg-[var(--bg)] text-[var(--ink)]">
      {/* Mobile Sidebar Backdrop */}
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-30 bg-black/40 lg:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {/* Sidebar */}
      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-72 flex-col border-r border-[var(--border-subtle)] bg-[var(--surface)] transition-transform lg:static lg:translate-x-0 ${
          sidebarOpen ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        <div className="flex items-center justify-between border-b border-[var(--border-subtle)] px-4 py-3.5">
          <div className="flex items-center gap-2.5">
            <BrandMark size={32} />
            <div>
              <h1 className="text-sm font-semibold leading-tight">{settings.assistantName}</h1>
              <p className="text-[11px] text-[var(--ink-muted)]">Web + Android Agent</p>
            </div>
          </div>
          <button
            onClick={() => setSidebarOpen(false)}
            className="rounded-lg p-1 text-[var(--ink-muted)] lg:hidden"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Navigation Tabs */}
        <nav className="grid grid-cols-2 gap-1.5 border-b border-[var(--border-subtle)] p-3">
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = tab === item.id;
            return (
              <button
                key={item.id}
                onClick={() => {
                  setTab(item.id);
                  setSidebarOpen(false);
                }}
                className={`flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium transition ${
                  active
                    ? "bg-[var(--primary-soft)] text-[var(--primary-soft-ink)]"
                    : "text-[var(--ink-muted)] hover:bg-[var(--surface-variant)]"
                }`}
              >
                <Icon className="h-4 w-4 shrink-0" />
                {item.label}
              </button>
            );
          })}
        </nav>

        {/* New Chat + History */}
        <div className="p-3">
          <button
            onClick={() => createConversation()}
            className="flex w-full items-center justify-center gap-2 rounded-xl bg-[var(--primary)] px-3 py-2.5 text-sm font-medium text-[var(--on-primary)] transition hover:opacity-90"
          >
            <Plus className="h-4 w-4" /> New Chat
          </button>
        </div>

        <div className="flex-1 overflow-y-auto px-2 pb-2">
          <p className="px-2 pb-1.5 font-mono text-[10px] uppercase tracking-wider text-[var(--ink-muted)]">
            Conversations
          </p>
          {conversations.length === 0 ? (
            <p className="px-2 py-4 text-xs text-[var(--ink-muted)]">
              No threads yet. Start chatting or explore Live Hub.
            </p>
          ) : (
            conversations.map((conv) => {
              const selected = conv.id === activeConvId && tab === "chat";
              return (
                <div
                  key={conv.id}
                  className={`group mb-1 flex items-center gap-1 rounded-xl px-2.5 py-2 text-sm transition ${
                    selected
                      ? "bg-[var(--surface-variant)] font-medium"
                      : "hover:bg-[var(--surface-variant)]/60"
                  }`}
                >
                  {editingId === conv.id ? (
                    <input
                      autoFocus
                      value={editingTitle}
                      onChange={(e) => setEditingTitle(e.target.value)}
                      onBlur={() => {
                        if (editingTitle.trim()) {
                          setConversations((prev) =>
                            prev.map((c) =>
                              c.id === conv.id ? { ...c, title: editingTitle.trim().slice(0, 60) } : c
                            )
                          );
                        }
                        setEditingId(null);
                      }}
                      onKeyDown={(e) => {
                        if (e.key === "Enter") (e.target as HTMLInputElement).blur();
                      }}
                      className="flex-1 rounded bg-[var(--bg)] px-2 py-0.5 text-xs outline-none"
                    />
                  ) : (
                    <button
                      onClick={() => {
                        setActiveConvId(conv.id);
                        setTab("chat");
                        setSidebarOpen(false);
                      }}
                      className="flex-1 truncate text-left text-[13px]"
                    >
                      {conv.title}
                    </button>
                  )}
                  <button
                    onClick={() => {
                      setEditingId(conv.id);
                      setEditingTitle(conv.title);
                    }}
                    className="hidden rounded p-1 text-[var(--ink-muted)] hover:text-[var(--ink)] group-hover:block"
                    aria-label="Rename"
                  >
                    <Edit3 className="h-3.5 w-3.5" />
                  </button>
                  <button
                    onClick={() => deleteConversation(conv.id)}
                    className="hidden rounded p-1 text-[var(--ink-muted)] hover:text-[var(--danger)] group-hover:block"
                    aria-label="Delete"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              );
            })
          )}
        </div>

        {/* Footer Controls */}
        <div className="border-t border-[var(--border-subtle)] p-3 space-y-2">
          <button
            onClick={() => setVoiceOpen(true)}
            className="flex w-full items-center justify-center gap-2 rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3 py-2 text-xs font-medium hover:border-[var(--primary)] hover:text-[var(--primary)]"
          >
            <Mic className="h-3.5 w-3.5" /> Start Voice Call
          </button>
          <button
            onClick={() => setSettingsOpen(true)}
            className="flex w-full items-center justify-between rounded-xl px-3 py-2 text-xs text-[var(--ink-muted)] hover:bg-[var(--surface-variant)]"
          >
            <span className="flex items-center gap-2">
              <Settings className="h-4 w-4" /> Settings & Providers
            </span>
            <span
              className={`h-2 w-2 rounded-full ${
                activeProviderInfo?.configured ? "bg-[var(--success)]" : "bg-[var(--warning)]"
              }`}
            />
          </button>
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Top Bar */}
        <header className="flex items-center justify-between border-b border-[var(--border-subtle)] bg-[var(--surface)]/90 px-4 py-2.5 backdrop-blur">
          <div className="flex items-center gap-2.5">
            <button
              onClick={() => setSidebarOpen(true)}
              className="rounded-lg p-1.5 text-[var(--ink-muted)] hover:bg-[var(--surface-variant)] lg:hidden"
              aria-label="Menu"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div className="flex items-center gap-1 rounded-full border border-[var(--border)] bg-[var(--bg)] p-0.5 text-xs">
              {(["groq", "gemini"] as ProviderId[]).map((p) => {
                const info = providers.find((x) => x.id === p);
                const selected = settings.provider === p;
                return (
                  <button
                    key={p}
                    onClick={() => setSettings((s) => ({ ...s, provider: p }))}
                    className={`flex items-center gap-1.5 rounded-full px-3 py-1 font-medium transition ${
                      selected
                        ? "bg-[var(--primary)] text-[var(--on-primary)]"
                        : "text-[var(--ink-muted)] hover:text-[var(--ink)]"
                    }`}
                  >
                    <span
                      className={`h-1.5 w-1.5 rounded-full ${
                        info?.configured ? "bg-emerald-300" : "bg-amber-300"
                      }`}
                    />
                    {p === "groq" ? "Groq" : "Gemini"}
                  </button>
                );
              })}
            </div>
            <span className="hidden font-mono text-[11px] text-[var(--ink-muted)] md:inline">
              {activeProviderInfo?.activeModel ?? ""}
            </span>
          </div>

          <div className="flex items-center gap-1.5">
            {tab === "chat" && activeConv && activeConv.messages.length > 0 && (
              <button
                onClick={clearActiveConversation}
                className="rounded-lg px-2.5 py-1.5 text-xs text-[var(--ink-muted)] hover:bg-[var(--surface-variant)]"
              >
                Clear
              </button>
            )}
            <button
              onClick={() => setVoiceOpen(true)}
              className="rounded-lg p-2 text-[var(--ink-muted)] hover:bg-[var(--surface-variant)] hover:text-[var(--primary)]"
              aria-label="Voice session"
            >
              <Mic className="h-4 w-4" />
            </button>
            <button
              onClick={() => setSettingsOpen(true)}
              className="rounded-lg p-2 text-[var(--ink-muted)] hover:bg-[var(--surface-variant)]"
              aria-label="Settings"
            >
              <Settings className="h-4 w-4" />
            </button>
          </div>
        </header>

        {/* Honest Status Banners */}
        {backendOffline && (
          <div className="flex items-center gap-2 border-b border-[var(--warning)]/25 bg-amber-500/10 px-4 py-2 text-xs text-[var(--warning)]">
            <AlertTriangle className="h-4 w-4 shrink-0" />
            <span>
              Backend API unreachable. Deploy to Vercel (with <code className="font-mono">/api</code>) or run local API dev server.
            </span>
          </div>
        )}
        {!backendOffline && authRequired && !authenticated && (
          <div className="flex items-center justify-between gap-2 border-b border-[var(--primary)]/25 bg-[var(--primary-soft)]/50 px-4 py-2 text-xs">
            <span>Access token required to use AI endpoints.</span>
            <button
              onClick={() => setSettingsOpen(true)}
              className="rounded-lg bg-[var(--primary)] px-3 py-1 font-medium text-[var(--on-primary)]"
            >
              Unlock
            </button>
          </div>
        )}

        {/* Active View */}
        <main className="flex min-h-0 flex-1 flex-col overflow-y-auto">
          {tab === "live" ? (
            <LiveHubView
              onAskAbout={(prompt) => {
                setTab("chat");
                void sendMessage(prompt);
              }}
            />
          ) : tab === "tasks" ? (
            <TasksView tasks={tasks} onChange={setTasks} provider={settings.provider} />
          ) : tab === "memory" ? (
            <MemoryView memories={memories} onChange={setMemories} />
          ) : (
            <div className="flex min-h-0 flex-1 flex-col">
              <div className="flex-1 overflow-y-auto px-4 py-6">
                {!activeConv || activeConv.messages.length === 0 ? (
                  <div className="mx-auto flex h-full max-w-2xl flex-col items-center justify-center text-center">
                    <BrandMark size={64} />
                    <h2 className="mt-5 text-2xl font-semibold tracking-tight">
                      How can {settings.assistantName} help?
                    </h2>
                    <p className="mt-2 max-w-md text-sm text-[var(--ink-muted)]">
                      Unified across Web & Android with shared personality, Groq & Gemini switching, voice interaction, and 10 live public APIs.
                    </p>
                    <div className="mt-7 grid w-full grid-cols-1 gap-2.5 sm:grid-cols-2">
                      {STARTER_PROMPTS.map((p) => (
                        <button
                          key={p}
                          onClick={() => void sendMessage(p)}
                          className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface)] px-4 py-3 text-left text-sm transition hover:border-[var(--primary)]"
                        >
                          {p}
                        </button>
                      ))}
                    </div>
                    {activeProviderInfo && !activeProviderInfo.configured && (
                      <p className="mt-6 rounded-xl border border-amber-500/30 bg-amber-500/10 px-4 py-2.5 text-xs text-[var(--warning)]">
                        {activeProviderInfo.displayName} API key is not configured on the backend yet. Add{" "}
                        <code className="font-mono">
                          {settings.provider === "groq" ? "GROQ_API_KEY" : "GEMINI_API_KEY"}
                        </code>{" "}
                        in Vercel Environment Variables.
                      </p>
                    )}
                  </div>
                ) : (
                  <div className="mx-auto max-w-3xl space-y-5">
                    {activeConv.messages.map((msg) => (
                      <div
                        key={msg.id}
                        className={`flex ${msg.role === "user" ? "justify-end" : "justify-start"}`}
                      >
                        <div
                          className={`max-w-[88%] rounded-2xl px-4 py-3 sm:max-w-[78%] ${
                            msg.role === "user"
                              ? "bg-[var(--primary)] text-[var(--on-primary)]"
                              : msg.isError
                                ? "border border-[var(--danger)]/40 bg-red-500/10 text-[var(--danger)]"
                                : "border border-[var(--border-subtle)] bg-[var(--surface)]"
                          }`}
                        >
                          {msg.role === "assistant" && !msg.isError ? (
                            <MarkdownView
                              content={msg.content || (msg.isStreaming ? "Thinking…" : "")}
                            />
                          ) : (
                            <p className="whitespace-pre-wrap text-[14.5px] leading-relaxed">
                              {msg.content}
                            </p>
                          )}

                          {msg.liveSources && msg.liveSources.length > 0 && (
                            <div className="mt-2.5 flex flex-wrap gap-1.5 border-t border-[var(--border-subtle)] pt-2">
                              {msg.liveSources.map((src, i) => (
                                <a
                                  key={i}
                                  href={src.sourceUrl ?? "#"}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  className="inline-flex items-center gap-1 rounded-full border border-[var(--border)] bg-[var(--bg)] px-2 py-0.5 text-[10px] text-[var(--ink-muted)] hover:text-[var(--primary)]"
                                >
                                  {src.source}
                                  {src.sourceUrl && <ExternalLink className="h-2.5 w-2.5" />}
                                </a>
                              ))}
                            </div>
                          )}

                          <div
                            className={`mt-2 flex items-center justify-between gap-3 text-[10px] ${
                              msg.role === "user" ? "text-white/70" : "text-[var(--ink-muted)]"
                            }`}
                          >
                            <span className="font-mono">
                              {msg.channel === "VOICE" ? "VOICE · " : ""}
                              {msg.provider ? `${msg.provider.toUpperCase()} · ` : ""}
                              {new Date(msg.createdAt).toLocaleTimeString([], {
                                hour: "2-digit",
                                minute: "2-digit",
                              })}
                            </span>
                            {msg.role === "assistant" && !msg.isStreaming && (
                              <div className="flex items-center gap-1">
                                <button
                                  onClick={() => {
                                    navigator.clipboard?.writeText(msg.content).catch(() => {});
                                    setCopiedId(msg.id);
                                    setTimeout(() => setCopiedId(null), 1500);
                                  }}
                                  className="rounded p-1 hover:bg-[var(--surface-variant)]"
                                  aria-label="Copy"
                                >
                                  {copiedId === msg.id ? (
                                    <Check className="h-3 w-3" />
                                  ) : (
                                    <Copy className="h-3 w-3" />
                                  )}
                                </button>
                                <button
                                  onClick={() => regenerateMessage(msg)}
                                  className="rounded p-1 hover:bg-[var(--surface-variant)]"
                                  aria-label="Regenerate"
                                >
                                  <RefreshCw className="h-3 w-3" />
                                </button>
                              </div>
                            )}
                          </div>
                        </div>
                      </div>
                    ))}
                    <div ref={scrollEndRef} />
                  </div>
                )}
              </div>

              {/* Composer */}
              <div className="border-t border-[var(--border-subtle)] bg-[var(--surface)]/90 px-4 py-3 backdrop-blur">
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    void sendMessage();
                  }}
                  className="mx-auto flex max-w-3xl items-end gap-2 rounded-2xl border border-[var(--border)] bg-[var(--bg)] p-2"
                >
                  <textarea
                    rows={1}
                    value={input}
                    onChange={(e) => setInput(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === "Enter" && !e.shiftKey) {
                        e.preventDefault();
                        void sendMessage();
                      }
                    }}
                    placeholder={`Message ${settings.assistantName} (English / Hindi / Hinglish)…`}
                    className="max-h-36 flex-1 resize-none bg-transparent px-2 py-1.5 text-sm outline-none placeholder:text-[var(--ink-muted)]"
                  />
                  {isStreaming ? (
                    <button
                      type="button"
                      onClick={() => abortRef.current?.abort()}
                      className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[var(--danger)] text-white"
                      aria-label="Stop generation"
                    >
                      <Square className="h-4 w-4 fill-current" />
                    </button>
                  ) : (
                    <button
                      type="submit"
                      disabled={!input.trim()}
                      className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[var(--primary)] text-[var(--on-primary)] transition hover:opacity-90 disabled:opacity-40"
                      aria-label="Send"
                    >
                      <Send className="h-4 w-4" />
                    </button>
                  )}
                </form>
              </div>
            </div>
          )}
        </main>
      </div>

      <VoiceOverlay
        open={voiceOpen}
        onClose={() => setVoiceOpen(false)}
        provider={settings.provider}
        settings={settings}
        memories={memories}
        tasks={tasks}
        history={activeConv?.messages ?? []}
        onAppendTurn={appendVoiceTurn}
      />

      <SettingsModal
        open={settingsOpen}
        onClose={() => setSettingsOpen(false)}
        settings={settings}
        onUpdateSettings={setSettings}
        providers={providers}
        health={health}
        authenticated={authenticated}
        authRequired={authRequired}
        onAuthChanged={() => void refreshBackendStatus()}
      />
    </div>
  );
}
