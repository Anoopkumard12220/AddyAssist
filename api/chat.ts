import { checkRequestAuth } from "./_lib/auth.js";
import { getDefaultProvider, resolveModelForProvider } from "./_lib/config.js";
import {
  applyCors,
  initSseStream,
  readJsonBody,
  sanitizeErrorMessage,
  sendError,
  sendJson,
  writeSseEvent,
  type ApiRequest,
  type ApiResponse,
} from "./_lib/http.js";
import { buildComposedSystemPrompt } from "./_lib/prompt.js";
import { generateCompletion, ProviderError, streamCompletion } from "./_lib/providers.js";
import { detectAndFetchLiveContext } from "./_lib/publicApis.js";
import { enforceRateLimit } from "./_lib/rateLimit.js";
import { validateChatRequest } from "./_lib/validation.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;
  if (req.method !== "POST") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use POST for /api/chat.");
    return;
  }

  const rl = enforceRateLimit(req, res, "chat");
  if (!rl.allowed) {
    sendError(res, 429, "RATE_LIMITED", "Too many requests. Please wait before sending again.", {
      retryAfterSeconds: rl.retryAfterSeconds,
    });
    return;
  }

  const auth = checkRequestAuth(req);
  if (!auth.authenticated) {
    sendError(res, 401, "UNAUTHORIZED", "Valid session or access token is required.");
    return;
  }

  const bodyRes = await readJsonBody(req, 128 * 1024);
  if (!bodyRes.ok) {
    sendError(res, 400, "INVALID_BODY", bodyRes.error);
    return;
  }

  const parsed = validateChatRequest(bodyRes.data);
  if (!parsed.ok) {
    sendError(res, 400, "VALIDATION_ERROR", parsed.error);
    return;
  }

  const chatReq = parsed.value;
  const provider = chatReq.provider ?? getDefaultProvider();
  const modelRes = resolveModelForProvider(provider, chatReq.model);
  if (!modelRes.ok) {
    sendError(res, 400, "INVALID_MODEL", modelRes.error);
    return;
  }
  const model = modelRes.model;

  // Ground live queries with keyless public APIs (weather, FX, crypto, HN, wiki, dictionary)
  const latestUser = [...chatReq.messages].reverse().find((m) => m.role === "user");
  const liveResults =
    chatReq.enablePublicTools && latestUser
      ? await detectAndFetchLiveContext(latestUser.content)
      : [];

  const systemPrompt = buildComposedSystemPrompt({
    channel: "CHAT",
    assistantName: chatReq.assistantName,
    personality: chatReq.personality,
    language: chatReq.language,
    providerName: provider === "groq" ? "Groq" : "Google Gemini",
    modelId: model,
    memories: chatReq.memories,
    tasks: chatReq.tasks,
    liveData: liveResults.map((r) => ({ source: r.source, summary: r.summary })),
    clientTimezone: chatReq.clientTimezone,
  });

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 28_000);
  req.on("close", () => controller.abort());

  try {
    if (chatReq.stream) {
      initSseStream(res);
      writeSseEvent(res, "meta", {
        provider,
        model,
        liveSources: liveResults.map((r) => ({
          tool: r.tool,
          source: r.source,
          title: r.title,
          sourceUrl: r.sourceUrl,
        })),
      });

      const result = await streamCompletion(
        {
          provider,
          model,
          systemPrompt,
          messages: chatReq.messages,
          signal: controller.signal,
        },
        (delta) => writeSseEvent(res, "delta", { text: delta })
      );

      writeSseEvent(res, "done", {
        provider: result.provider,
        model: result.model,
        text: result.text,
      });
      res.end();
      return;
    }

    const result = await generateCompletion({
      provider,
      model,
      systemPrompt,
      messages: chatReq.messages,
      signal: controller.signal,
    });

    sendJson(res, 200, {
      ok: true,
      provider: result.provider,
      model: result.model,
      reply: result.text,
      usage: result.usage,
      liveSources: liveResults.map((r) => ({
        tool: r.tool,
        source: r.source,
        title: r.title,
        summary: r.summary,
        sourceUrl: r.sourceUrl,
      })),
    });
  } catch (err) {
    if (chatReq.stream && res.headersSent) {
      const code = err instanceof ProviderError ? err.code : "STREAM_ERROR";
      const message =
        err instanceof ProviderError ? err.message : sanitizeErrorMessage(err);
      writeSseEvent(res, "error", { code, message, provider });
      res.end();
      return;
    }

    if (err instanceof ProviderError) {
      sendError(res, err.statusCode, err.code, err.message, { provider: err.provider });
      return;
    }
    sendError(res, 502, "CHAT_FAILED", sanitizeErrorMessage(err), { provider });
  } finally {
    clearTimeout(timeout);
  }
}
