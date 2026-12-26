import { isAuthRequired } from "./_lib/auth.js";
import { getDefaultProvider, getProviderConfigs, getPublicModeForProvider } from "./_lib/config.js";
import { applyCors, sendError, sendJson, type ApiRequest, type ApiResponse } from "./_lib/http.js";
import { loadSystemPromptSections } from "./_lib/prompt.js";
import { PUBLIC_TOOL_CATALOG } from "./_lib/publicApis.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;
  if (req.method !== "GET") {
    sendError(res, 405, "METHOD_NOT_ALLOWED", "Use GET for /api/health.");
    return;
  }

  const providers = getProviderConfigs();
  const promptSections = loadSystemPromptSections();
  const defaultProv = getDefaultProvider();

  sendJson(res, 200, {
    ok: true,
    service: "addyassist",
    version: "2.0.0",
    timestamp: new Date().toISOString(),
    authRequired: isAuthRequired(),
    defaultMode: getPublicModeForProvider(defaultProv),
    defaultProvider: defaultProv,
    configuredProviders: providers.filter((p) => p.configured).length,
    promptSectionsLoaded: promptSections.size,
    publicToolsAvailable: PUBLIC_TOOL_CATALOG.length,
    modes: providers.map((p) => ({
      mode: p.mode,
      label: p.displayName,
      available: p.configured,
    })),
  });
}
