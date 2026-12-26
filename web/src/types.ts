export type ProviderId = "groq" | "gemini";
export type PersonalityPreset = "BALANCED" | "CONCISE" | "MENTOR" | "WARM";
export type LanguagePreference = "AUTO" | "ENGLISH" | "HINDI" | "HINGLISH";
export type ThemeMode = "SYSTEM" | "LIGHT" | "DARK";
export type MemoryCategory = "PREFERENCE" | "PROFILE" | "PROJECT" | "FACT" | "CONSTRAINT";
export type TaskPriority = "LOW" | "NORMAL" | "HIGH" | "URGENT";

export interface LiveSourceRef {
  tool: string;
  source: string;
  title: string;
  sourceUrl?: string;
}

export interface ChatMessage {
  id: string;
  role: "user" | "assistant";
  content: string;
  createdAt: number;
  provider?: ProviderId;
  model?: string;
  channel?: "CHAT" | "VOICE";
  isError?: boolean;
  isStreaming?: boolean;
  liveSources?: LiveSourceRef[];
}

export interface Conversation {
  id: string;
  title: string;
  pinned?: boolean;
  updatedAt: number;
  messages: ChatMessage[];
}

export interface MemoryItem {
  id: string;
  content: string;
  category: MemoryCategory;
  pinned: boolean;
  updatedAt: number;
}

export interface TaskItem {
  id: string;
  title: string;
  priority: TaskPriority;
  category: string;
  dueIso: string | null;
  completed: boolean;
  createdAt: number;
}

export interface AppSettings {
  assistantName: string;
  personality: PersonalityPreset;
  language: LanguagePreference;
  theme: ThemeMode;
  provider: ProviderId;
  enablePublicTools: boolean;
  voiceAutoSpeak: boolean;
}

export interface ProviderInfo {
  id: ProviderId;
  displayName: string;
  defaultModel: string;
  recommendedModels: string[];
  configured: boolean;
  activeModel: string;
  docsUrl: string;
}

export interface HealthResponse {
  ok: boolean;
  service: string;
  version: string;
  runtime: string;
  authRequired: boolean;
  securityNotice: string;
  defaultProvider: ProviderId;
  configuredProviders: number;
  promptSectionsLoaded: number;
  publicToolsAvailable: number;
}

export interface PublicToolMeta {
  id: string;
  name: string;
  provider: string;
  description: string;
  exampleQuery: string;
}

export interface PublicToolResult {
  tool: string;
  source: string;
  sourceUrl: string;
  title: string;
  summary: string;
  data: Record<string, unknown>;
  fetchedAt: string;
}
