export type ProviderId = "groq" | "gemini";
export type AssistantMode = "normal" | "pro";

export interface ProviderModelConfig {
  id: ProviderId;
  mode: AssistantMode;
  displayName: string;
  modeLabel: string;
  tagline: string;
  defaultModel: string;
  recommendedModels: string[];
  configured: boolean;
  activeModel: string;
}

// Official active defaults (verified Dec 2026)
export const DEFAULT_GROQ_MODEL = "openai/gpt-oss-120b";
export const GROQ_RECOMMENDED_MODELS = [
  "openai/gpt-oss-120b",
  "openai/gpt-oss-20b",
  "qwen/qwen3.6-27b",
];

export const DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite";
export const GEMINI_RECOMMENDED_MODELS = [
  "gemini-3.5-flash-lite",
  "gemini-3.8-flash",
  "gemini-helium",
];

const MODEL_ID_REGEX = /^[a-zA-Z0-9][a-zA-Z0-9._:/-]{1,95}$/;

export function isValidModelId(model: string): boolean {
  return MODEL_ID_REGEX.test(model);
}

export function isProviderId(value: unknown): value is ProviderId {
  return value === "groq" || value === "gemini";
}

/**
 * Maps public consumer mode names ("normal" / "pro") AND internal provider IDs
 * cleanly without exposing vendor names in the user interface.
 */
export function resolveProviderFromInput(value: unknown): ProviderId | null {
  if (typeof value !== "string") return null;
  const norm = value.trim().toLowerCase();
  if (norm === "normal" || norm === "core" || norm === "fast" || norm === "groq") {
    return "groq";
  }
  if (norm === "pro" || norm === "ultra" || norm === "gemini") {
    return "gemini";
  }
  return null;
}

export function getPublicModeForProvider(provider: ProviderId): AssistantMode {
  return provider === "gemini" ? "pro" : "normal";
}

export function getPublicModeLabel(provider: ProviderId): string {
  return provider === "gemini" ? "Pro" : "Normal";
}

export function getGroqApiKey(): string | null {
  const key = process.env.GROQ_API_KEY?.trim();
  return key && key.length > 0 ? key : null;
}

export function getGeminiApiKey(): string | null {
  const key = process.env.GEMINI_API_KEY?.trim();
  return key && key.length > 0 ? key : null;
}

export function getDefaultProvider(): ProviderId {
  const raw = process.env.DEFAULT_AI_PROVIDER?.trim().toLowerCase();
  if (raw === "gemini" || raw === "pro") return "gemini";
  if (raw === "groq" || raw === "normal") return "groq";
  if (!getGroqApiKey() && getGeminiApiKey()) return "gemini";
  return "groq";
}

export function resolveModelForProvider(
  provider: ProviderId,
  requestedModel?: string
): { ok: true; model: string } | { ok: false; error: string } {
  const envModel =
    provider === "groq"
      ? process.env.GROQ_MODEL?.trim()
      : process.env.GEMINI_MODEL?.trim();
  const defaultModel =
    provider === "groq" ? DEFAULT_GROQ_MODEL : DEFAULT_GEMINI_MODEL;

  const candidate = requestedModel?.trim() || envModel || defaultModel;

  if (!isValidModelId(candidate)) {
    return {
      ok: false,
      error: "Invalid model identifier format.",
    };
  }

  if (provider === "groq" && candidate.toLowerCase().startsWith("gemini-")) {
    return {
      ok: false,
      error: `Model "${candidate}" is incompatible with Normal mode.`,
    };
  }
  if (
    provider === "gemini" &&
    (candidate.includes("/") || candidate.toLowerCase().startsWith("llama-"))
  ) {
    return {
      ok: false,
      error: `Model "${candidate}" is incompatible with Pro mode.`,
    };
  }

  return { ok: true, model: candidate };
}

export function getProviderConfigs(): ProviderModelConfig[] {
  const groqModelRes = resolveModelForProvider("groq");
  const geminiModelRes = resolveModelForProvider("gemini");

  return [
    {
      id: "groq",
      mode: "normal",
      displayName: "Normal",
      modeLabel: "Normal · Fast Intelligence",
      tagline: "Instant everyday answers, planning & live lookups",
      defaultModel: DEFAULT_GROQ_MODEL,
      recommendedModels: GROQ_RECOMMENDED_MODELS,
      configured: Boolean(getGroqApiKey()),
      activeModel: groqModelRes.ok ? groqModelRes.model : DEFAULT_GROQ_MODEL,
    },
    {
      id: "gemini",
      mode: "pro",
      displayName: "Pro",
      modeLabel: "Pro · Deep Reasoning",
      tagline: "Rich structured analysis, code architecture & complex synthesis",
      defaultModel: DEFAULT_GEMINI_MODEL,
      recommendedModels: GEMINI_RECOMMENDED_MODELS,
      configured: Boolean(getGeminiApiKey()),
      activeModel: geminiModelRes.ok ? geminiModelRes.model : DEFAULT_GEMINI_MODEL,
    },
  ];
}

export function getRateLimitPerMinute(): number {
  const raw = Number(process.env.RATE_LIMIT_PER_MINUTE ?? "30");
  if (!Number.isFinite(raw) || raw < 1) return 30;
  return Math.min(Math.floor(raw), 300);
}
