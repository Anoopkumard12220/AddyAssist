import {
  getGeminiApiKey,
  getGroqApiKey,
  getPublicModeLabel,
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

function isReasoningModel(model: string): boolean {
  const m = model.toLowerCase();
  return m.includes("gpt-oss") || m.includes("qwen3") || m.includes("r1");
}

function getApiKeyOrThrow(provider: ProviderId): string {
  const key = provider === "groq" ? getGroqApiKey() : getGeminiApiKey();
  if (!key) {
    const modeName = getPublicModeLabel(provider);
    throw new ProviderError(
      provider,
      503,
      "PROVIDER_NOT_CONFIGURED",
      `${modeName} mode is currently unavailable. Please try again later or switch modes.`
    );
  }
  return key;
}

function mapUpstreamStatus(provider: ProviderId, status: number, bodyText: string): ProviderError {
  const modeName = getPublicModeLabel(provider);
  const safeSnippet = sanitizeErrorMessage(bodyText).slice(0, 140);

  if (status === 401 || status === 403) {
    return new ProviderError(
      provider,
      401,
      "INVALID_API_KEY",
      `${modeName} mode authentication failed. Please contact the administrator.`
    );
  }
  if (status === 404) {
    return new ProviderError(
      provider,
      400,
      "MODEL_NOT_FOUND",
      `${modeName} mode is temporarily misconfigured. ${safeSnippet}`
    );
  }
  if (status === 429) {
    return new ProviderError(
      provider,
      429,
      "RATE_LIMITED",
      `${modeName} mode is busy right now. Please wait a moment or try switching modes.`
    );
  }
  return new ProviderError(
    provider,
    502,
    "UPSTREAM_ERROR",
    `${modeName} mode encountered a temporary error (HTTP ${status}).`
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
    const bodyObj: Record<string, unknown> = {
      model,
      messages: [{ role: "system", content: req.systemPrompt }, ...req.messages],
      temperature: req.temperature ?? 0.6,
      // Give reasoning models (gpt-oss-120b) generous room so internal reasoning never starves content
      max_tokens: isReasoningModel(model)
        ? Math.max(req.maxTokens ?? 1400, 256)
        : req.maxTokens ?? 1400,
      stream: false,
    };
    if (isReasoningModel(model)) {
      bodyObj.reasoning_effort = "low";
    }

    const response = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      signal: req.signal,
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify(bodyObj),
    });

    if (!response.ok) {
      throw mapUpstreamStatus("groq", response.status, await response.text());
    }

    const json = (await response.json()) as {
      model?: string;
      choices?: Array<{
        message?: { content?: string | null; reasoning?: string | null };
      }>;
      usage?: { prompt_tokens?: number; completion_tokens?: number; total_tokens?: number };
    };
    const msg = json.choices?.[0]?.message;
    const text = (msg?.content ?? "").trim() || "";
    if (!text) {
      throw new ProviderError(
        "groq",
        502,
        "EMPTY_RESPONSE",
        "Normal mode returned an empty response. Please retry."
      );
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
        temperature: req.temperature ?? 0.65,
        maxOutputTokens: req.maxTokens ?? 1800,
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
    throw new ProviderError(
      "gemini",
      502,
      "EMPTY_RESPONSE",
      "Pro mode returned an empty response. Please retry."
    );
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
    const bodyObj: Record<string, unknown> = {
      model,
      messages: [{ role: "system", content: req.systemPrompt }, ...req.messages],
      temperature: req.temperature ?? 0.6,
      max_tokens: isReasoningModel(model)
        ? Math.max(req.maxTokens ?? 1800, 512)
        : req.maxTokens ?? 1800,
      stream: true,
    };
    if (isReasoningModel(model)) {
      bodyObj.reasoning_effort = "low";
    }

    const response = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      signal: req.signal,
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify(bodyObj),
    });

    if (!response.ok) {
      throw mapUpstreamStatus("groq", response.status, await response.text());
    }
    if (!response.body) {
      throw new ProviderError("groq", 502, "NO_STREAM", "Streaming unavailable.");
    }

    const fullText = await consumeSseLines(
      response.body,
      (dataStr) => {
        if (dataStr === "[DONE]") return null;
        const chunk = JSON.parse(dataStr) as {
          choices?: Array<{ delta?: { content?: string | null } }>;
        };
        return chunk.choices?.[0]?.delta?.content ?? "";
      },
      onDelta
    );

    if (!fullText.trim()) {
      throw new ProviderError(
        "groq",
        502,
        "EMPTY_RESPONSE",
        "Normal mode returned an empty response. Please try again."
      );
    }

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
        temperature: req.temperature ?? 0.65,
        maxOutputTokens: req.maxTokens ?? 2000,
      },
    }),
  });

  if (!response.ok) {
    throw mapUpstreamStatus("gemini", response.status, await response.text());
  }
  if (!response.body) {
    throw new ProviderError("gemini", 502, "NO_STREAM", "Streaming unavailable.");
  }

  const fullText = await consumeSseLines(
    response.body,
    (dataStr) => {
      const chunk = JSON.parse(dataStr) as {
        candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
      };
      return (
        chunk.candidates?.[0]?.content?.parts
          ?.map((p) => p.text ?? "")
          .join("") ?? ""
      );
    },
    onDelta
  );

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
        if (delta === null) return fullText;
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
  mode: string;
  model: string;
  latencyMs: number;
  message: string;
  errorCode?: string;
}> {
  const modelRes = resolveModelForProvider(provider, requestedModel);
  const modeName = getPublicModeLabel(provider);
  if (!modelRes.ok) {
    return {
      ok: false,
      provider,
      mode: modeName.toLowerCase(),
      model: requestedModel ?? "",
      latencyMs: 0,
      message: modelRes.error,
      errorCode: "INVALID_MODEL",
    };
  }

  const started = Date.now();
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 14_000);
    try {
      await generateCompletion({
        provider,
        model: modelRes.model,
        systemPrompt: "Reply with the single word Ready.",
        messages: [{ role: "user", content: "Ping" }],
        // Enough room for reasoning models like openai/gpt-oss-120b!
        maxTokens: 256,
        temperature: 0,
        signal: controller.signal,
      });
    } finally {
      clearTimeout(timer);
    }
    return {
      ok: true,
      provider,
      mode: modeName.toLowerCase(),
      model: modelRes.model,
      latencyMs: Date.now() - started,
      message: `${modeName} mode is online and responsive.`,
    };
  } catch (err) {
    const latencyMs = Date.now() - started;
    if (err instanceof ProviderError) {
      return {
        ok: false,
        provider,
        mode: modeName.toLowerCase(),
        model: modelRes.model,
        latencyMs,
        message: err.message,
        errorCode: err.code,
      };
    }
    return {
      ok: false,
      provider,
      mode: modeName.toLowerCase(),
      model: modelRes.model,
      latencyMs,
      message: sanitizeErrorMessage(err),
      errorCode: "CONNECTION_FAILED",
    };
  }
}
