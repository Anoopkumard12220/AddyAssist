import {
  getGeminiApiKey,
  getGroqApiKey,
  resolveModelForProvider,
  type ProviderId,
} from "./config.js";
import { sanitizeErrorMessage } from "./http.js";
import type { ChatTurnMessage } from "./validation.js";

export interface ProviderGenerationRequest {
  provider: ProviderId;
  model?: string;
  systemPrompt: string;
  messages: ChatTurnMessage[];
  temperature?: number;
  maxTokens?: number;
  signal?: AbortSignal;
}

export interface ProviderGenerationResult {
  provider: ProviderId;
  model: string;
  text: string;
  usage?: {
    promptTokens?: number;
    completionTokens?: number;
    totalTokens?: number;
  };
}

export class ProviderError extends Error {
  readonly code: string;
  readonly statusCode: number;
  readonly provider: ProviderId;

  constructor(provider: ProviderId, statusCode: number, code: string, message: string) {
    super(message);
    this.provider = provider;
    this.statusCode = statusCode;
    this.code = code;
  }
}

function getApiKeyOrThrow(provider: ProviderId): string {
  const key = provider === "groq" ? getGroqApiKey() : getGeminiApiKey();
  if (!key) {
    const envName = provider === "groq" ? "GROQ_API_KEY" : "GEMINI_API_KEY";
    throw new ProviderError(
      provider,
      503,
      "PROVIDER_NOT_CONFIGURED",
      `${provider === "groq" ? "Groq" : "Google Gemini"} is not configured on the backend. Add ${envName} in Vercel Environment Variables.`
    );
  }
  return key;
}

function mapUpstreamStatus(provider: ProviderId, status: number, bodyText: string): ProviderError {
  const label = provider === "groq" ? "Groq" : "Google Gemini";
  const safeSnippet = sanitizeErrorMessage(bodyText).slice(0, 180);

  if (status === 401 || status === 403) {
    return new ProviderError(
      provider,
      401,
      "INVALID_API_KEY",
      `${label} rejected the configured API key (HTTP ${status}). Verify your key in Vercel Environment Variables.`
    );
  }
  if (status === 404) {
    return new ProviderError(
      provider,
      400,
      "MODEL_NOT_FOUND",
      `${label} model was not found or is unavailable for your account (HTTP 404). ${safeSnippet}`
    );
  }
  if (status === 429) {
    return new ProviderError(
      provider,
      429,
      "RATE_LIMITED",
      `${label} rate limit reached (HTTP 429). Wait briefly or switch providers manually.`
    );
  }
  return new ProviderError(
    provider,
    502,
    "UPSTREAM_ERROR",
    `${label} API error (HTTP ${status}). ${safeSnippet}`
  );
}

export async function generateCompletion(
  req: ProviderGenerationRequest
): Promise<ProviderGenerationResult> {
  const apiKey = getApiKeyOrThrow(req.provider);
  const modelRes = resolveModelForProvider(req.provider, req.model);
  if (!modelRes.ok) {
    throw new ProviderError(req.provider, 400, "INVALID_MODEL", modelRes.error);
  }
  const model = modelRes.model;

  if (req.provider === "groq") {
    const response = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      signal: req.signal,
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify({
        model,
        messages: [{ role: "system", content: req.systemPrompt }, ...req.messages],
        temperature: req.temperature ?? 0.6,
        max_tokens: req.maxTokens ?? 1400,
        stream: false,
      }),
    });

    if (!response.ok) {
      throw mapUpstreamStatus("groq", response.status, await response.text());
    }

    const json = (await response.json()) as {
      model?: string;
      choices?: Array<{ message?: { content?: string } }>;
      usage?: { prompt_tokens?: number; completion_tokens?: number; total_tokens?: number };
    };
    const text = json.choices?.[0]?.message?.content?.trim() ?? "";
    if (!text) {
      throw new ProviderError("groq", 502, "EMPTY_RESPONSE", "Groq returned an empty response.");
    }
    return {
      provider: "groq",
      model: json.model ?? model,
      text,
      usage: json.usage
        ? {
            promptTokens: json.usage.prompt_tokens,
            completionTokens: json.usage.completion_tokens,
            totalTokens: json.usage.total_tokens,
          }
        : undefined,
    };
  }

  // Google Gemini REST API (official v1beta generateContent)
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`;
  const response = await fetch(url, {
    method: "POST",
    signal: req.signal,
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": apiKey,
    },
    body: JSON.stringify({
      systemInstruction: {
        parts: [{ text: req.systemPrompt }],
      },
      contents: req.messages.map((m) => ({
        role: m.role === "assistant" ? "model" : "user",
        parts: [{ text: m.content }],
      })),
      generationConfig: {
        temperature: req.temperature ?? 0.6,
        maxOutputTokens: req.maxTokens ?? 1400,
      },
    }),
  });

  if (!response.ok) {
    throw mapUpstreamStatus("gemini", response.status, await response.text());
  }

  const json = (await response.json()) as {
    candidates?: Array<{
      content?: { parts?: Array<{ text?: string }> };
    }>;
    usageMetadata?: {
      promptTokenCount?: number;
      candidatesTokenCount?: number;
      totalTokenCount?: number;
    };
  };
  const text =
    json.candidates?.[0]?.content?.parts
      ?.map((p) => p.text ?? "")
      .join("")
      .trim() ?? "";
  if (!text) {
    throw new ProviderError("gemini", 502, "EMPTY_RESPONSE", "Google Gemini returned an empty response.");
  }
  return {
    provider: "gemini",
    model,
    text,
    usage: json.usageMetadata
      ? {
          promptTokens: json.usageMetadata.promptTokenCount,
          completionTokens: json.usageMetadata.candidatesTokenCount,
          totalTokens: json.usageMetadata.totalTokenCount,
        }
      : undefined,
  };
}

export async function streamCompletion(
  req: ProviderGenerationRequest,
  onDelta: (delta: string) => void
): Promise<ProviderGenerationResult> {
  const apiKey = getApiKeyOrThrow(req.provider);
  const modelRes = resolveModelForProvider(req.provider, req.model);
  if (!modelRes.ok) {
    throw new ProviderError(req.provider, 400, "INVALID_MODEL", modelRes.error);
  }
  const model = modelRes.model;

  if (req.provider === "groq") {
    const response = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      signal: req.signal,
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify({
        model,
        messages: [{ role: "system", content: req.systemPrompt }, ...req.messages],
        temperature: req.temperature ?? 0.6,
        max_tokens: req.maxTokens ?? 1400,
        stream: true,
      }),
    });

    if (!response.ok) {
      throw mapUpstreamStatus("groq", response.status, await response.text());
    }
    if (!response.body) {
      throw new ProviderError("groq", 502, "NO_STREAM", "Groq did not return a readable stream.");
    }

    const fullText = await consumeSseLines(response.body, (dataStr) => {
      if (dataStr === "[DONE]") return null;
      const chunk = JSON.parse(dataStr) as {
        choices?: Array<{ delta?: { content?: string } }>;
      };
      return chunk.choices?.[0]?.delta?.content ?? "";
    }, onDelta);

    return { provider: "groq", model, text: fullText };
  }

  // Google Gemini SSE streaming endpoint
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:streamGenerateContent?alt=sse`;
  const response = await fetch(url, {
    method: "POST",
    signal: req.signal,
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": apiKey,
    },
    body: JSON.stringify({
      systemInstruction: {
        parts: [{ text: req.systemPrompt }],
      },
      contents: req.messages.map((m) => ({
        role: m.role === "assistant" ? "model" : "user",
        parts: [{ text: m.content }],
      })),
      generationConfig: {
        temperature: req.temperature ?? 0.6,
        maxOutputTokens: req.maxTokens ?? 1400,
      },
    }),
  });

  if (!response.ok) {
    throw mapUpstreamStatus("gemini", response.status, await response.text());
  }
  if (!response.body) {
    throw new ProviderError("gemini", 502, "NO_STREAM", "Google Gemini did not return a readable stream.");
  }

  const fullText = await consumeSseLines(response.body, (dataStr) => {
    const chunk = JSON.parse(dataStr) as {
      candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
    };
    return (
      chunk.candidates?.[0]?.content?.parts
        ?.map((p) => p.text ?? "")
        .join("") ?? ""
    );
  }, onDelta);

  return { provider: "gemini", model, text: fullText };
}

async function consumeSseLines(
  body: ReadableStream<Uint8Array>,
  extractDelta: (dataStr: string) => string | null,
  onDelta: (delta: string) => void
): Promise<string> {
  const reader = body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let fullText = "";

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });

    const lines = buffer.split(/\r?\n/);
    buffer = lines.pop() ?? "";

    for (const rawLine of lines) {
      const line = rawLine.trim();
      if (!line.startsWith("data:")) continue;
      const payload = line.slice(5).trim();
      if (!payload) continue;
      try {
        const delta = extractDelta(payload);
        if (delta === null) {
          return fullText;
        }
        if (delta.length > 0) {
          fullText += delta;
          onDelta(delta);
        }
      } catch {
        // Ignore partial non-JSON heartbeat lines
      }
    }
  }
  return fullText;
}

export async function testProviderConnection(
  provider: ProviderId,
  requestedModel?: string
): Promise<{
  ok: boolean;
  provider: ProviderId;
  model: string;
  latencyMs: number;
  message: string;
  errorCode?: string;
}> {
  const modelRes = resolveModelForProvider(provider, requestedModel);
  if (!modelRes.ok) {
    return {
      ok: false,
      provider,
      model: requestedModel ?? "",
      latencyMs: 0,
      message: modelRes.error,
      errorCode: "INVALID_MODEL",
    };
  }

  const started = Date.now();
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 12_000);
    try {
      await generateCompletion({
        provider,
        model: modelRes.model,
        systemPrompt: "Respond with the single word OK.",
        messages: [{ role: "user", content: "Ping" }],
        maxTokens: 16,
        temperature: 0,
        signal: controller.signal,
      });
    } finally {
      clearTimeout(timer);
    }
    return {
      ok: true,
      provider,
      model: modelRes.model,
      latencyMs: Date.now() - started,
      message: `Connected to ${provider === "groq" ? "Groq" : "Google Gemini"} (${modelRes.model}).`,
    };
  } catch (err) {
    const latencyMs = Date.now() - started;
    if (err instanceof ProviderError) {
      return {
        ok: false,
        provider,
        model: modelRes.model,
        latencyMs,
        message: err.message,
        errorCode: err.code,
      };
    }
    return {
      ok: false,
      provider,
      model: modelRes.model,
      latencyMs,
      message: sanitizeErrorMessage(err),
      errorCode: "CONNECTION_FAILED",
    };
  }
}
