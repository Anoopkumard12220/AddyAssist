import { checkRequestAuth } from "./_lib/auth.js";
import { getDefaultProvider, isProviderId } from "./_lib/config.js";
import {
  applyCors,
  readJsonBody,
  sanitizeErrorMessage,
  sendError,
  sendJson,
  type ApiRequest,
  type ApiResponse,
} from "./_lib/http.js";
import { generateCompletion, ProviderError } from "./_lib/providers.js";
import { enforceRateLimit } from "./_lib/rateLimit.js";

interface ExtractedTask {
  title: string;
  priority: "LOW" | "NORMAL" | "HIGH" | "URGENT";
  category: string;
  dueIso: string | null;
  reminderSuggested: boolean;
  confidence: "ai" | "heuristic";
}

function extractTaskHeuristic(input: string, now = new Date()): ExtractedTask {
  const lower = input.toLowerCase();
  let priority: ExtractedTask["priority"] = "NORMAL";
  if (/\b(urgent|asap|critical|immediately|abhi)\b/i.test(lower)) priority = "URGENT";
  else if (/\b(important|high priority|zaroori|must)\b/i.test(lower)) priority = "HIGH";
  else if (/\b(later|whenever|low priority|someday)\b/i.test(lower)) priority = "LOW";

  let category = "GENERAL";
  if (/\b(security|cyber|ctf|vuln|audit|research)\b/i.test(lower)) category = "SECURITY";
  else if (/\b(code|bug|deploy|api|app|android|web|vercel|git)\b/i.test(lower)) category = "DEV";
  else if (/\b(study|exam|read|learn|course|notes)\b/i.test(lower)) category = "STUDY";
  else if (/\b(call|meet|meeting|email|reply|message)\b/i.test(lower)) category = "PEOPLE";
  else if (/\b(buy|pay|bill|gym|doctor|medicine|groceries)\b/i.test(lower)) category = "PERSONAL";

  const due = new Date(now.getTime());
  let hasDue = false;
  if (/\b(tomorrow|kal)\b/i.test(lower)) {
    due.setDate(due.getDate() + 1);
    due.setHours(9, 0, 0, 0);
    hasDue = true;
  } else if (/\b(today|aaj|tonight)\b/i.test(lower)) {
    due.setHours(/\btonight|raat\b/i.test(lower) ? 20 : 18, 0, 0, 0);
    hasDue = true;
  }

  const inMinutes = lower.match(/\bin\s+(\d{1,3})\s*(?:min|mins|minute|minutes)\b/);
  const inHours = lower.match(/\bin\s+(\d{1,2})\s*(?:hr|hrs|hour|hours)\b/);
  if (inMinutes) {
    due.setTime(now.getTime() + Number(inMinutes[1]) * 60_000);
    hasDue = true;
  } else if (inHours) {
    due.setTime(now.getTime() + Number(inHours[1]) * 3_600_000);
    hasDue = true;
  }

  const timeMatch = lower.match(/\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b/);
  if (timeMatch) {
    let hour = Number(timeMatch[1]);
    const min = Number(timeMatch[2] ?? "0");
    if (timeMatch[3] === "pm" && hour < 12) hour += 12;
    if (timeMatch[3] === "am" && hour === 12) hour = 0;
    due.setHours(hour, min, 0, 0);
    if (!hasDue && due.getTime() <= now.getTime()) due.setDate(due.getDate() + 1);
    hasDue = true;
  }

  const cleanedTitle = input
    .replace(/^(please\s+)?(remind me|add a? ?task|create a? ?task|mujhe yaad dilana|yaad dila dena)\s*(to|about|ki|tomorrow|kal|today|aaj)?\s*/i, "")
    .replace(/[.\s]+$/, "")
    .trim();

  return {
    title: (cleanedTitle || input.trim()).slice(0, 140),
    priority,
    category,
    dueIso: hasDue ? due.toISOString() : null,
    reminderSuggested: hasDue || /\b(remind|yaad)\b/i.test(lower),
    confidence: "heuristic",
  };
}

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;
  if (req.method !== "POST") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use POST for /api/tasks.");
    return;
  }

  const rl = enforceRateLimit(req, res, "tasks");
  if (!rl.allowed) {
    sendError(res, 429, "RATE_LIMITED", "Too many task requests. Please wait.", {
      retryAfterSeconds: rl.retryAfterSeconds,
    });
    return;
  }

  const auth = checkRequestAuth(req);
  if (!auth.authenticated) {
    sendError(res, 401, "UNAUTHORIZED", "Valid session or access token is required.");
    return;
  }

  const bodyRes = await readJsonBody(req, 32 * 1024);
  if (!bodyRes.ok) {
    sendError(res, 400, "INVALID_BODY", bodyRes.error);
    return;
  }

  const obj = bodyRes.data as Record<string, unknown>;
  const text = typeof obj.text === "string" ? obj.text.trim() : "";
  if (!text) {
    sendError(res, 400, "VALIDATION_ERROR", "text is required to extract a task.");
    return;
  }
  if (text.length > 1000) {
    sendError(res, 400, "VALIDATION_ERROR", "text exceeds 1,000 characters.");
    return;
  }

  const useAi = obj.useAi === true;
  if (!useAi) {
    sendJson(res, 200, {
      ok: true,
      mode: "heuristic",
      task: extractTaskHeuristic(text),
    });
    return;
  }

  const provider = isProviderId(obj.provider) ? obj.provider : getDefaultProvider();
  try {
    const result = await generateCompletion({
      provider,
      systemPrompt:
        `You extract a single task from the user's English/Hindi/Hinglish text. Current UTC time: ${new Date().toISOString()}.\n` +
        `Reply ONLY with valid JSON: {"title": string, "priority": "LOW"|"NORMAL"|"HIGH"|"URGENT", "category": string, "dueIso": string|null, "reminderSuggested": boolean}`,
      messages: [{ role: "user", content: text }],
      maxTokens: 200,
      temperature: 0.1,
    });

    const jsonMatch = result.text.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error("AI did not return JSON.");
    const rawTask = JSON.parse(jsonMatch[0]) as Partial<ExtractedTask>;
    const validPriority = new Set(["LOW", "NORMAL", "HIGH", "URGENT"]);

    sendJson(res, 200, {
      ok: true,
      mode: "ai",
      provider: result.provider,
      model: result.model,
      task: {
        title: typeof rawTask.title === "string" && rawTask.title.trim() ? rawTask.title.trim().slice(0, 140) : text.slice(0, 140),
        priority: validPriority.has(rawTask.priority ?? "") ? rawTask.priority! : "NORMAL",
        category: typeof rawTask.category === "string" ? rawTask.category.toUpperCase().slice(0, 24) : "GENERAL",
        dueIso: typeof rawTask.dueIso === "string" ? rawTask.dueIso : null,
        reminderSuggested: Boolean(rawTask.reminderSuggested),
        confidence: "ai",
      },
    });
  } catch (err) {
    if (err instanceof ProviderError && err.code === "PROVIDER_NOT_CONFIGURED") {
      // Transparently return deterministic extraction marked clearly as heuristic fallback
      sendJson(res, 200, {
        ok: true,
        mode: "heuristic_fallback",
        notice: err.message,
        task: extractTaskHeuristic(text),
      });
      return;
    }
    sendError(
      res,
      err instanceof ProviderError ? err.statusCode : 502,
      err instanceof ProviderError ? err.code : "TASK_PARSE_FAILED",
      sanitizeErrorMessage(err)
    );
  }
}
