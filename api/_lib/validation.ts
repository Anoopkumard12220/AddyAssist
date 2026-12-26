import { resolveProviderFromInput, type ProviderId } from "./config.js";

export interface ChatTurnMessage {
  role: "user" | "assistant";
  content: string;
}

export interface ValidatedChatRequest {
  provider?: ProviderId;
  model?: string;
  messages: ChatTurnMessage[];
  stream: boolean;
  assistantName?: string;
  personality: "BALANCED" | "CONCISE" | "MENTOR" | "WARM";
  language: "AUTO" | "ENGLISH" | "HINDI" | "HINGLISH";
  clientTimezone?: string;
  enablePublicTools: boolean;
  memories: Array<{ content: string; category?: string }>;
  tasks: Array<{ title: string; status?: string; dueAt?: string }>;
}

const VALID_PERSONALITIES = new Set(["BALANCED", "CONCISE", "MENTOR", "WARM"]);
const VALID_LANGUAGES = new Set(["AUTO", "ENGLISH", "HINDI", "HINGLISH"]);

export function validateChatRequest(
  raw: unknown
): { ok: true; value: ValidatedChatRequest } | { ok: false; error: string } {
  if (!raw || typeof raw !== "object") {
    return { ok: false, error: "Request body must be a JSON object." };
  }
  const obj = raw as Record<string, unknown>;

  let provider: ProviderId | undefined;
  const rawModeOrProvider = obj.mode ?? obj.provider;
  if (rawModeOrProvider !== undefined && rawModeOrProvider !== null && rawModeOrProvider !== "") {
    const resolved = resolveProviderFromInput(rawModeOrProvider);
    if (!resolved) {
      return { ok: false, error: 'Invalid mode. Supported values are "normal" and "pro".' };
    }
    provider = resolved;
  }

  let model: string | undefined;
  if (typeof obj.model === "string" && obj.model.trim().length > 0) {
    model = obj.model.trim();
  }

  if (!Array.isArray(obj.messages) || obj.messages.length === 0) {
    return { ok: false, error: "messages must be a non-empty array." };
  }
  if (obj.messages.length > 40) {
    return { ok: false, error: "messages array cannot exceed 40 turns per request." };
  }

  const messages: ChatTurnMessage[] = [];
  let totalChars = 0;
  for (const item of obj.messages) {
    if (!item || typeof item !== "object") {
      return { ok: false, error: "Each message must be an object with role and content." };
    }
    const m = item as Record<string, unknown>;
    if (m.role !== "user" && m.role !== "assistant") {
      return { ok: false, error: 'Message role must be "user" or "assistant".' };
    }
    if (typeof m.content !== "string") {
      return { ok: false, error: "Message content must be a string." };
    }
    const trimmed = m.content.trim();
    if (trimmed.length === 0) {
      return { ok: false, error: "Message content cannot be empty." };
    }
    if (trimmed.length > 8000) {
      return { ok: false, error: "Individual message exceeds 8,000 characters." };
    }
    totalChars += trimmed.length;
    messages.push({ role: m.role, content: trimmed });
  }

  if (totalChars > 48000) {
    return { ok: false, error: "Combined conversation history exceeds 48,000 characters." };
  }

  const personalityRaw =
    typeof obj.personality === "string" ? obj.personality.toUpperCase() : "BALANCED";
  const personality = (
    VALID_PERSONALITIES.has(personalityRaw) ? personalityRaw : "BALANCED"
  ) as ValidatedChatRequest["personality"];

  const languageRaw =
    typeof obj.language === "string" ? obj.language.toUpperCase() : "AUTO";
  const language = (
    VALID_LANGUAGES.has(languageRaw) ? languageRaw : "AUTO"
  ) as ValidatedChatRequest["language"];

  const memories: Array<{ content: string; category?: string }> = [];
  if (Array.isArray(obj.memories)) {
    for (const mem of obj.memories.slice(0, 25)) {
      if (mem && typeof mem === "object") {
        const mm = mem as Record<string, unknown>;
        if (typeof mm.content === "string" && mm.content.trim()) {
          memories.push({
            content: mm.content.trim().slice(0, 300),
            category: typeof mm.category === "string" ? mm.category.slice(0, 24) : "FACT",
          });
        }
      }
    }
  }

  const tasks: Array<{ title: string; status?: string; dueAt?: string }> = [];
  if (Array.isArray(obj.tasks)) {
    for (const t of obj.tasks.slice(0, 25)) {
      if (t && typeof t === "object") {
        const tt = t as Record<string, unknown>;
        if (typeof tt.title === "string" && tt.title.trim()) {
          tasks.push({
            title: tt.title.trim().slice(0, 180),
            status: typeof tt.status === "string" ? tt.status.slice(0, 24) : "PENDING",
            dueAt: typeof tt.dueAt === "string" ? tt.dueAt.slice(0, 48) : undefined,
          });
        }
      }
    }
  }

  return {
    ok: true,
    value: {
      provider,
      model,
      messages,
      stream: obj.stream === true,
      assistantName:
        typeof obj.assistantName === "string" && obj.assistantName.trim()
          ? obj.assistantName.trim().slice(0, 40)
          : undefined,
      personality,
      language,
      clientTimezone:
        typeof obj.clientTimezone === "string" && obj.clientTimezone.trim()
          ? obj.clientTimezone.trim().slice(0, 64)
          : undefined,
      enablePublicTools: obj.enablePublicTools !== false,
      memories,
      tasks,
    },
  };
}

export function stripMarkdownForSpeech(markdown: string): string {
  return markdown
    .replace(/```chart[\s\S]*?```/g, " Visual chart displayed in chat. ")
    .replace(/```[\s\S]*?```/g, " Code snippet saved in chat. ")
    .replace(/`([^`]+)`/g, "$1")
    .replace(/!\[([^\]]*)\]\([^)]+\)/g, "$1")
    .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1")
    .replace(/^#{1,6}\s+/gm, "")
    .replace(/[*_~>#|]+/g, " ")
    .replace(/\s{2,}/g, " ")
    .trim();
}
