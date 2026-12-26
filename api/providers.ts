import { isAuthRequired } from "./_lib/auth.js";
import { getDefaultProvider, getProviderConfigs, getPublicModeForProvider } from "./_lib/config.js";
import { applyCors, sendError, sendJson, type ApiRequest, type ApiResponse } from "./_lib/http.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;
  if (req.method !== "GET") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use GET for /api/providers.");
    return;
  }

  const defaultProv = getDefaultProvider();
  const configs = getProviderConfigs();

  sendJson(res, 200, {
    ok: true,
    defaultMode: getPublicModeForProvider(defaultProv),
    defaultProvider: defaultProv,
    authRequired: isAuthRequired(),
    // Clean public mode list (no raw vendor names or internal model strings exposed to end users)
    modes: configs.map((c) => ({
      mode: c.mode,
      label: c.displayName,
      modeLabel: c.modeLabel,
      tagline: c.tagline,
      available: c.configured,
    })),
    providers: configs.map((c) => ({
      id: c.id,
      mode: c.mode,
      displayName: c.displayName,
      configured: c.configured,
    })),
  });
}
