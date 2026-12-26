import { checkRequestAuth } from "../_lib/auth.js";
import { resolveProviderFromInput } from "../_lib/config.js";
import {
  applyCors,
  readJsonBody,
  sendError,
  sendJson,
  type ApiRequest,
  type ApiResponse,
} from "../_lib/http.js";
import { testProviderConnection } from "../_lib/providers.js";
import { enforceRateLimit } from "../_lib/rateLimit.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;
  if (req.method !== "POST") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use POST for /api/providers/test.");
    return;
  }

  const rl = enforceRateLimit(req, res, "provider_test");
  if (!rl.allowed) {
    sendError(res, 429, "RATE_LIMITED", "Too many checks. Please wait briefly.", {
      retryAfterSeconds: rl.retryAfterSeconds,
    });
    return;
  }

  const auth = checkRequestAuth(req);
  if (!auth.authenticated) {
    sendError(res, 401, "UNAUTHORIZED", "Authentication required.");
    return;
  }

  const bodyRes = await readJsonBody(req, 8 * 1024);
  if (!bodyRes.ok) {
    sendError(res, 400, "INVALID_BODY", bodyRes.error);
    return;
  }

  const payload = bodyRes.data as Record<string, unknown>;
  const provider = resolveProviderFromInput(payload.mode ?? payload.provider);
  if (!provider) {
    sendError(res, 400, "INVALID_PROVIDER", 'Mode must be "normal" or "pro".');
    return;
  }

  const requestedModel =
    typeof payload.model === "string" && payload.model.trim() ? payload.model.trim() : undefined;

  const result = await testProviderConnection(provider, requestedModel);
  const status = result.ok ? 200 : result.errorCode === "PROVIDER_NOT_CONFIGURED" ? 503 : result.errorCode === "INVALID_API_KEY" ? 401 : 502;
  sendJson(res, status, result);
}
