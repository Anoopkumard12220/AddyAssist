import type {
  AppSettings,
  HealthResponse,
  LiveSourceRef,
  MemoryItem,
  ProviderId,
  ProviderInfo,
  PublicToolMeta,
  PublicToolResult,
  TaskItem,
} from "../types";

export class ApiError extends Error {
  status: number;
  code: string;
  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

async function parseError(res: Response): Promise<ApiError> {
  try {
    const json = (await res.json()) as {
      error?: { code?: string; message?: string };
      message?: string;
      errorCode?: string;
    };
    return new ApiError(
      res.status,
      json.error?.code ?? json.errorCode ?? `HTTP_${res.status}`,
      json.error?.message ?? json.message ?? `Request failed (HTTP ${res.status})`
    );
  } catch {
    return new ApiError(res.status, `HTTP_${res.status}`, `Request failed (HTTP ${res.status})`);
  }
}

export const apiClient = {
  async health(): Promise<HealthResponse> {
    const res = await fetch("/api/health", { credentials: "include" });
    if (!res.ok) throw await parseError(res);
    return (await res.json()) as HealthResponse;
  },

  async providers(): Promise<{
    defaultProvider: ProviderId;
    authRequired: boolean;
    providers: ProviderInfo[];
  }> {
    const res = await fetch("/api/providers", { credentials: "include" });
    if (!res.ok) throw await parseError(res);
    return (await res.json()) as {
      defaultProvider: ProviderId;
      authRequired: boolean;
      providers: ProviderInfo[];
    };
  },

  async testProvider(
    provider: ProviderId,
    model?: string
  ): Promise<{
    ok: boolean;
    provider: ProviderId;
    model: string;
    latencyMs: number;
    message: string;
    errorCode?: string;
  }> {
    const res = await fetch("/api/providers/test", {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ provider, model }),
    });
    const data = (await res.json()) as {
      ok: boolean;
      provider: ProviderId;
      model: string;
      latencyMs: number;
      message: string;
      errorCode?: string;
    };
    return data;
  },

  async authStatus(): Promise<{
    authRequired: boolean;
    authenticated: boolean;
    method: string;
  }> {
    const res = await fetch("/api/auth/session", { credentials: "include" });
    if (!res.ok) throw await parseError(res);
    return (await res.json()) as {
      authRequired: boolean;
      authenticated: boolean;
      method: string;
    };
  },

  async signIn(token: string): Promise<void> {
    const res = await fetch("/api/auth/session", {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token }),
    });
    if (!res.ok) throw await parseError(res);
  },

  async signOut(): Promise<void> {
    await fetch("/api/auth/session", {
      method: "DELETE",
      credentials: "include",
    });
  },

  async streamChat(params: {
    provider: ProviderId;
    messages: Array<{ role: "user" | "assistant"; content: string }>;
    settings: AppSettings;
    memories: MemoryItem[];
    tasks: TaskItem[];
    signal?: AbortSignal;
    onMeta?: (meta: { provider: ProviderId; model: string; liveSources: LiveSourceRef[] }) => void;
    onDelta: (delta: string) => void;
    onDone: (info: { provider: ProviderId; model: string; text: string }) => void;
  }): Promise<void> {
    const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || "Asia/Kolkata";
    const res = await fetch("/api/chat", {
      method: "POST",
      credentials: "include",
      signal: params.signal,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        provider: params.provider,
        stream: true,
        assistantName: params.settings.assistantName,
        personality: params.settings.personality,
        language: params.settings.language,
        enablePublicTools: params.settings.enablePublicTools,
        clientTimezone: tz,
        messages: params.messages.slice(-24),
        memories: params.memories
          .slice()
          .sort((a, b) => Number(b.pinned) - Number(a.pinned))
          .slice(0, 12)
          .map((m) => ({ content: m.content, category: m.category })),
        tasks: params.tasks
          .filter((t) => !t.completed)
          .slice(0, 12)
          .map((t) => ({ title: t.title, status: "PENDING", dueAt: t.dueIso ?? undefined })),
      }),
    });

    if (!res.ok) {
      throw await parseError(res);
    }
    if (!res.body) {
      throw new ApiError(502, "NO_STREAM", "Backend did not return a stream.");
    }

    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let buffer = "";
    let currentEvent = "message";

    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });

      const blocks = buffer.split("\n\n");
      buffer = blocks.pop() ?? "";

      for (const block of blocks) {
        let dataLine = "";
        currentEvent = "message";
        for (const line of block.split(/\r?\n/)) {
          if (line.startsWith("event:")) currentEvent = line.slice(6).trim();
          else if (line.startsWith("data:")) dataLine += line.slice(5).trim();
        }
        if (!dataLine) continue;
        const payload = JSON.parse(dataLine) as Record<string, unknown>;
        if (currentEvent === "meta") {
          params.onMeta?.({
            provider: payload.provider as ProviderId,
            model: String(payload.model ?? ""),
            liveSources: (payload.liveSources as LiveSourceRef[]) ?? [],
          });
        } else if (currentEvent === "delta") {
          params.onDelta(String(payload.text ?? ""));
        } else if (currentEvent === "done") {
          params.onDone({
            provider: payload.provider as ProviderId,
            model: String(payload.model ?? ""),
            text: String(payload.text ?? ""),
          });
        } else if (currentEvent === "error") {
          throw new ApiError(
            502,
            String(payload.code ?? "STREAM_ERROR"),
            String(payload.message ?? "Streaming failed.")
          );
        }
      }
    }
  },

  async voiceTurn(params: {
    provider: ProviderId;
    messages: Array<{ role: "user" | "assistant"; content: string }>;
    settings: AppSettings;
    memories: MemoryItem[];
    tasks: TaskItem[];
  }): Promise<{
    provider: ProviderId;
    model: string;
    reply: string;
    spokenText: string;
    liveSources: LiveSourceRef[];
  }> {
    const res = await fetch("/api/voice", {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        provider: params.provider,
        assistantName: params.settings.assistantName,
        personality: params.settings.personality,
        language: params.settings.language,
        enablePublicTools: params.settings.enablePublicTools,
        clientTimezone: Intl.DateTimeFormat().resolvedOptions().timeZone || "Asia/Kolkata",
        messages: params.messages.slice(-10),
        memories: params.memories.slice(0, 10).map((m) => ({ content: m.content, category: m.category })),
        tasks: params.tasks.filter((t) => !t.completed).slice(0, 10).map((t) => ({ title: t.title })),
      }),
    });
    if (!res.ok) throw await parseError(res);
    return (await res.json()) as {
      provider: ProviderId;
      model: string;
      reply: string;
      spokenText: string;
      liveSources: LiveSourceRef[];
    };
  },

  async extractTask(text: string, provider: ProviderId, useAi: boolean): Promise<{
    mode: string;
    notice?: string;
    task: {
      title: string;
      priority: "LOW" | "NORMAL" | "HIGH" | "URGENT";
      category: string;
      dueIso: string | null;
    };
  }> {
    const res = await fetch("/api/tasks", {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ text, provider, useAi }),
    });
    if (!res.ok) throw await parseError(res);
    return (await res.json()) as {
      mode: string;
      notice?: string;
      task: {
        title: string;
        priority: "LOW" | "NORMAL" | "HIGH" | "URGENT";
        category: string;
        dueIso: string | null;
      };
    };
  },

  async listTools(): Promise<PublicToolMeta[]> {
    const res = await fetch("/api/tools", { credentials: "include" });
    if (!res.ok) throw await parseError(res);
    const json = (await res.json()) as { tools: PublicToolMeta[] };
    return json.tools;
  },

  async runTool(tool: string, query: string): Promise<PublicToolResult> {
    const res = await fetch("/api/tools", {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ tool, query }),
    });
    if (!res.ok) throw await parseError(res);
    const json = (await res.json()) as { result: PublicToolResult };
    return json.result;
  },
};
