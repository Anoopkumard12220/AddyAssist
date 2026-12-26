import { checkRequestAuth } from "./_lib/auth.js";
import { getDefaultProvider, resolveModelForProvider } from "./_lib/config.js";
import {
  applyCors,
  readJsonBody,
  sanitizeErrorMessage,
  sendError,
  sendJson,
  type ApiRequest,
  type ApiResponse,
} from "./_lib/http.js";
import { buildComposedSystemPrompt } from "./_lib/prompt.js";
import { generateCompletion, ProviderError } from "./_lib/providers.js";
import { detectAndFetchLiveContext } from "./_lib/publicApis.js";
import { enforceRateLimit } from "./_lib/rateLimit.js";
import { stripMarkdownForSpeech, validateChatRequest } from "./_lib/validation.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;
  if (req.method !== "POST") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use POST for /api/voice.");
    return;
  }

  const rl = enforceRateLimit(req, res, "voice");
  if (!rl.allowed) {
    sendError(res, 429, "RATE_LIMITED", "Too many voice turns. Please pause briefly.", {
      retryAfterSeconds: rl.retryAfterSeconds,
    });
    return;
  }

  const auth = checkRequestAuth(req);
  if (!auth.authenticated) {
    sendError(res, 401, "UNAUTHORIZED", "Valid session or access token is required.");
    return;
  }

  const bodyRes = await readJsonBody(req, 64 * 1024);
  if (!bodyRes.ok) {
    sendError(res, 400, "INVALID_BODY", bodyRes.error);
    return;
  }

  const parsed = validateChatRequest(bodyRes.data);
  if (!parsed.ok) {
    sendError(res, 400, "VALIDATION_ERROR", parsed.error);
    return;
  }

  const voiceReq = parsed.value;
  const provider = voiceReq.provider ?? getDefaultProvider();
  const modelRes = resolveModelForProvider(provider, voiceReq.model);
  if (!modelRes.ok) {
    sendError(res, 400, "INVALID_MODEL", modelRes.error);
    return;
  }
  const model = modelRes.model;

  const latestUser = [...voiceReq.messages].reverse().find((m) => m.role === "user");
  const liveResults =
    voiceReq.enablePublicTools && latestUser
      ? await detectAndFetchLiveContext(latestUser.content)
      : [];

  const systemPrompt = buildComposedSystemPrompt({
    channel: "VOICE",
    assistantName: voiceReq.assistantName,
    personality: voiceReq.personality,
    language: voiceReq.language,
    providerName: provider === "groq" ? "Groq" : "Google Gemini",
    modelId: model,
    memories: voiceReq.memories,
    tasks: voiceReq.tasks,
    liveData: liveResults.map((r) => ({ source: r.source, summary: r.summary })),
    clientTimezone: voiceReq.clientTimezone,
  });

  try {
    const result = await generateCompletion({
      provider,
      model,
      systemPrompt,
      messages: voiceReq.messages.slice(-12),
      maxTokens: 280,
      temperature: 0.55,
    });

    sendJson(res, 200, {
      ok: true,
      provider: result.provider,
      model: result.model,
      reply: result.text,
      spokenText: stripMarkdownForSpeech(result.text),
      liveSources: liveResults.map((r) => ({
        tool: r.tool,
        source: r.source,
        title: r.title,
      })),
    });
  } catch (err) {
    if (err instanceof ProviderError) {
      sendError(res, err.statusCode, err.code, err.message, { provider: err.provider });
      return;
    }
    sendError(res, 502, "VOICE_FAILED", sanitizeErrorMessage(err), { provider });
  }
}
