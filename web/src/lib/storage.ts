import type { AppSettings, Conversation, MemoryItem, TaskItem } from "../types";

// Note: Browser localStorage stores ONLY non-secret user workspace data.
// Provider API keys and auth tokens are NEVER stored in localStorage.
const KEYS = {
  conversations: "addyassist_conversations_v1",
  memories: "addyassist_memories_v1",
  tasks: "addyassist_tasks_v1",
  settings: "addyassist_settings_v1",
};

export const DEFAULT_SETTINGS: AppSettings = {
  assistantName: "AddyAssist",
  personality: "BALANCED",
  language: "AUTO",
  theme: "SYSTEM",
  provider: "groq",
  enablePublicTools: true,
  voiceAutoSpeak: true,
};

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function writeJson<T>(key: string, value: T): void {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Storage quota exceeded or blocked
  }
}

export const storage = {
  loadConversations: (): Conversation[] => readJson<Conversation[]>(KEYS.conversations, []),
  saveConversations: (list: Conversation[]) => writeJson(KEYS.conversations, list),
  loadMemories: (): MemoryItem[] => readJson<MemoryItem[]>(KEYS.memories, []),
  saveMemories: (list: MemoryItem[]) => writeJson(KEYS.memories, list),
  loadTasks: (): TaskItem[] => readJson<TaskItem[]>(KEYS.tasks, []),
  saveTasks: (list: TaskItem[]) => writeJson(KEYS.tasks, list),
  loadSettings: (): AppSettings => ({
    ...DEFAULT_SETTINGS,
    ...readJson<Partial<AppSettings>>(KEYS.settings, {}),
  }),
  saveSettings: (settings: AppSettings) => writeJson(KEYS.settings, settings),
};

export function createId(prefix: string): string {
  return `${prefix}_${crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}_${Math.random().toString(36).slice(2, 8)}`}`;
}
