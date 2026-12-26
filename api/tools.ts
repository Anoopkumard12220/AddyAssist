import {
  applyCors,
  getQueryParam,
  readJsonBody,
  sanitizeErrorMessage,
  sendError,
  sendJson,
  type ApiRequest,
  type ApiResponse,
} from "./_lib/http.js";
import { isPublicToolId, PUBLIC_TOOL_CATALOG, runPublicTool } from "./_lib/publicApis.js";
import { enforceRateLimit } from "./_lib/rateLimit.js";

export default async function handler(req: ApiRequest, res: ApiResponse): Promise<void> {
  if (applyCors(req, res)) return;

  if (req.method === "GET") {
    const tool = getQueryParam(req, "tool");
    const q = getQueryParam(req, "q");

    if (!tool) {
      sendJson(res, 200, {
        ok: true,
        tools: PUBLIC_TOOL_CATALOG,
      });
      return;
    }

    const rl = enforceRateLimit(req, res, "tools");
    if (!rl.allowed) {
      sendError(res, 429, "RATE_LIMITED", "Too many live lookup requests.", {
        retryAfterSeconds: rl.retryAfterSeconds,
      });
      return;
    }

    if (!isPublicToolId(tool)) {
      sendError(res, 400, "INVALID_TOOL", `Unknown tool "${tool}".`);
      return;
    }

    try {
      const result = await runPublicTool(tool, q);
      sendJson(res, 200, { ok: true, result });
    } catch (err) {
      sendError(res, 502, "TOOL_FAILED", sanitizeErrorMessage(err), { tool });
    }
    return;
  }

  if (req.method === "POST") {
    const rl = enforceRateLimit(req, res, "tools");
    if (!rl.allowed) {
      sendError(res, 429, "RATE_LIMITED", "Too many live lookup requests.", {
        retryAfterSeconds: rl.retryAfterSeconds,
      });
      return;
    }

    const bodyRes = await readJsonBody(req, 8 * 1024);
    if (!bodyRes.ok) {
      sendError(res, 400, "INVALID_BODY", bodyRes.error);
      return;
    }
    const obj = bodyRes.data as Record<string, unknown>;
    const tool = typeof obj.tool === "string" ? obj.tool.trim() : "";
    const query = typeof obj.query === "string" ? obj.query.trim() : "";

    if (!isPublicToolId(tool)) {
      sendError(res, 400, "INVALID_TOOL", `Unknown tool "${tool}".`);
      return;
    }

    try {
      const result = await runPublicTool(tool, query);
      sendJson(res, 200, { ok: true, result });
    } catch (err) {
      sendError(res, 502, "TOOL_FAILED", sanitizeErrorMessage(err), { tool });
    }
    return;
  }

  sendError(res, 405, "METHOD_NOT_ALLOWED", "Use GET or POST for /api/tools.");
}
