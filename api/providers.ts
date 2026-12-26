import { isAuthRequired } from "./_lib/auth.js";
import { getDefaultProvider, getProviderConfigs } from "./_lib/config.js";
import { applyCors, sendError, sendJson, type ApiRequest, type ApiResponse } from "./_lib/http.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;
  if (req.method !== "GET") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use GET for /api/providers.");
    return;
  }

  sendJson(res, 200, {
    ok: true,
    defaultProvider: getDefaultProvider(),
    authRequired: isAuthRequired(),
    providers: getProviderConfigs(),
  });
}
