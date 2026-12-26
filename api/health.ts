import { isAuthRequired } from "./_lib/auth.js";
import { getDefaultProvider, getProviderConfigs } from "./_lib/config.js";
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
  const configuredCount = providers.filter((p) => p.configured).length;

  sendJson(res, 200, {
    ok: true,
    service: "addyassist-backend",
    version: "1.0.0",
    timestamp: new Date().toISOString(),
    runtime: `node-${process.version}`,
    authRequired: isAuthRequired(),
    securityNotice: isAuthRequired()
      ? "Access control enabled (ADDYASSIST_ACCESS_TOKEN configured)."
      : "Open preview mode: set ADDYASSIST_ACCESS_TOKEN in Vercel before public production use.",
    defaultProvider: getDefaultProvider(),
    configuredProviders: configuredCount,
    promptSectionsLoaded: promptSections.size,
    publicToolsAvailable: PUBLIC_TOOL_CATALOG.length,
    providers: providers.map((p) => ({
      id: p.id,
      displayName: p.displayName,
      configured: p.configured,
      activeModel: p.activeModel,
    })),
  });
}
