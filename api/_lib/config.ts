export type ProviderId = "groq" | "gemini";

export interface ProviderModelConfig {
  id: ProviderId;
  displayName: string;
  defaultModel: string;
  recommendedModels: string[];
  configured: boolean;
  activeModel: string;
  apiBase: string;
  docsUrl: string;
}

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
  if (raw === "gemini") return "gemini";
  if (raw === "groq") return "groq";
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
      error: `Invalid model ID format for ${provider}. Only alphanumeric characters and . _ : / - are allowed.`,
    };
  }

  // Cross-provider sanity check to catch obvious mismatches early
  if (provider === "groq" && candidate.toLowerCase().startsWith("gemini-")) {
    return {
      ok: false,
      error: `Model "${candidate}" is a Gemini model and cannot be used with Groq.`,
    };
  }
  if (
    provider === "gemini" &&
    (candidate.includes("/") || candidate.toLowerCase().startsWith("llama-"))
  ) {
    return {
      ok: false,
      error: `Model "${candidate}" does not look like a Google Gemini model ID.`,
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
      displayName: "Groq",
      defaultModel: DEFAULT_GROQ_MODEL,
      recommendedModels: GROQ_RECOMMENDED_MODELS,
      configured: Boolean(getGroqApiKey()),
      activeModel: groqModelRes.ok ? groqModelRes.model : DEFAULT_GROQ_MODEL,
      apiBase: "https://api.groq.com/openai/v1",
      docsUrl: "https://console.groq.com/docs/models",
    },
    {
      id: "gemini",
      displayName: "Google Gemini",
      defaultModel: DEFAULT_GEMINI_MODEL,
      recommendedModels: GEMINI_RECOMMENDED_MODELS,
      configured: Boolean(getGeminiApiKey()),
      activeModel: geminiModelRes.ok ? geminiModelRes.model : DEFAULT_GEMINI_MODEL,
      apiBase: "https://generativelanguage.googleapis.com/v1beta",
      docsUrl: "https://aistudio.google.com/docs/models",
    },
  ];
}

export function getRateLimitPerMinute(): number {
  const raw = Number(process.env.RATE_LIMIT_PER_MINUTE ?? "30");
  if (!Number.isFinite(raw) || raw < 1) return 30;
  return Math.min(Math.floor(raw), 300);
}
