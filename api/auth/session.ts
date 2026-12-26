import {
  checkRequestAuth,
  clearSessionCookie,
  createSessionCookieValue,
  getConfiguredAccessToken,
  isAuthRequired,
  safeTokenEquals,
  setSessionCookie,
} from "../_lib/auth.js";
import {
  applyCors,
  readJsonBody,
  sendError,
  sendJson,
  type ApiRequest,
  type ApiResponse,
} from "../_lib/http.js";
import { enforceRateLimit } from "../_lib/rateLimit.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;

  if (req.method === "GET") {
    const auth = checkRequestAuth(req);
    sendJson(res, 200, {
      ok: true,
      authRequired: auth.authRequired,
      authenticated: auth.authenticated,
      method: auth.method,
    });
    return;
  }

  if (req.method === "DELETE") {
    clearSessionCookie(res);
    sendJson(res, 200, { ok: true, authenticated: false });
    return;
  }

  if (req.method !== "POST") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use GET, POST, or DELETE for /api/auth/session.");
    return;
  }

  const rl = enforceRateLimit(req, res, "auth_session");
  if (!rl.allowed) {
    sendError(res, 429, "RATE_LIMITED", "Too many sign-in attempts. Please wait.", {
      retryAfterSeconds: rl.retryAfterSeconds,
    });
    return;
  }

  if (!isAuthRequired()) {
    sendJson(res, 200, {
      ok: true,
      authRequired: false,
      authenticated: true,
      message: "Backend is running in open preview mode (no ADDYASSIST_ACCESS_TOKEN set).",
    });
    return;
  }

  const bodyRes = await readJsonBody(req, 4 * 1024);
  if (!bodyRes.ok) {
    sendError(res, 400, "INVALID_BODY", bodyRes.error);
    return;
  }

  const token = (bodyRes.data as Record<string, unknown>).token;
  if (typeof token !== "string" || token.trim().length === 0) {
    sendError(res, 400, "MISSING_TOKEN", "Access token is required.");
    return;
  }

  const expected = getConfiguredAccessToken()!;
  if (!safeTokenEquals(token.trim(), expected)) {
    sendError(res, 401, "INVALID_TOKEN", "Invalid access token.");
    return;
  }

  const cookieVal = createSessionCookieValue();
  setSessionCookie(req, res, cookieVal);
  sendJson(res, 200, {
    ok: true,
    authRequired: true,
    authenticated: true,
    method: "cookie",
  });
}
