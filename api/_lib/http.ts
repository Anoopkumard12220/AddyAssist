import type { IncomingMessage, ServerResponse } from "node:http";

export interface ApiRequest extends IncomingMessage {
  body?: unknown;
  query?: Record<string, string | string[] | undefined>;
}

export type ApiResponse = ServerResponse;

export function applySecurityHeaders(res: ApiResponse): void {
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("X-Frame-Options", "DENY");
  res.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
  res.setHeader("Cache-Control", "no-store");
}

export function applyCors(req: ApiRequest, res: ApiResponse): boolean {
  const origin = req.headers.origin;
  const allowlistRaw = process.env.ALLOWED_ORIGINS?.trim();

  if (origin) {
    if (allowlistRaw) {
      const allowed = allowlistRaw
        .split(",")
        .map((o) => o.trim())
        .filter(Boolean);
      const isLocal =
        /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin);
      if (allowed.includes(origin) || isLocal) {
        res.setHeader("Access-Control-Allow-Origin", origin);
        res.setHeader("Access-Control-Allow-Credentials", "true");
        res.setHeader("Vary", "Origin");
      }
    } else {
      // Allow same-origin / preview origin cleanly without wildcard credentials
      res.setHeader("Access-Control-Allow-Origin", origin);
      res.setHeader("Access-Control-Allow-Credentials", "true");
      res.setHeader("Vary", "Origin");
    }
  }

  res.setHeader(
    "Access-Control-Allow-Methods",
    "GET, POST, DELETE, OPTIONS"
  );
  res.setHeader(
    "Access-Control-Allow-Headers",
    "Content-Type, Authorization, X-Requested-With"
  );

  if (req.method === "OPTIONS") {
    res.statusCode = 204;
    res.end();
    return true;
  }
  return false;
}

export function sendJson(
  res: ApiResponse,
  statusCode: number,
  payload: unknown
): void {
  applySecurityHeaders(res);
  res.statusCode = statusCode;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.end(JSON.stringify(payload));
}

export function sendError(
  res: ApiResponse,
  statusCode: number,
  code: string,
  message: string,
  extra?: Record<string, unknown>
): void {
  sendJson(res, statusCode, {
    ok: false,
    error: {
      code,
      message,
      ...(extra ?? {}),
    },
  });
}

export function getQueryParam(req: ApiRequest, key: string): string | undefined {
  if (req.query && key in req.query) {
    const val = req.query[key];
    return Array.isArray(val) ? val[0] : val;
  }
  try {
    const url = new URL(req.url ?? "/", "http://localhost");
    const val = url.searchParams.get(key);
    return val ?? undefined;
  } catch {
    return undefined;
  }
}

export async function readJsonBody(
  req: ApiRequest,
  maxBytes = 128 * 1024
): Promise<{ ok: true; data: unknown } | { ok: false; error: string }> {
  if (req.body !== undefined && req.body !== null) {
    if (typeof req.body === "string") {
      if (Buffer.byteLength(req.body, "utf8") > maxBytes) {
        return { ok: false, error: "Request payload exceeds size limit." };
      }
      try {
        return { ok: true, data: JSON.parse(req.body) };
      } catch {
        return { ok: false, error: "Invalid JSON body." };
      }
    }
    return { ok: true, data: req.body };
  }

  return new Promise((resolve) => {
    const chunks: Buffer[] = [];
    let total = 0;
    let settled = false;

    req.on("data", (chunk: Buffer | string) => {
      if (settled) return;
      const buf = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk);
      total += buf.length;
      if (total > maxBytes) {
        settled = true;
        resolve({ ok: false, error: "Request payload exceeds size limit." });
        req.destroy();
        return;
      }
      chunks.push(buf);
    });

    req.on("end", () => {
      if (settled) return;
      settled = true;
      if (total === 0) {
        resolve({ ok: true, data: {} });
        return;
      }
      try {
        const text = Buffer.concat(chunks).toString("utf8");
        resolve({ ok: true, data: JSON.parse(text) });
      } catch {
        resolve({ ok: false, error: "Invalid JSON body." });
      }
    });

    req.on("error", () => {
      if (settled) return;
      settled = true;
      resolve({ ok: false, error: "Failed to read request body." });
    });
  });
}

export function initSseStream(res: ApiResponse): void {
  applySecurityHeaders(res);
  res.statusCode = 200;
  res.setHeader("Content-Type", "text/event-stream; charset=utf-8");
  res.setHeader("Cache-Control", "no-cache, no-transform");
  res.setHeader("Connection", "keep-alive");
  res.setHeader("X-Accel-Buffering", "no");
  if (typeof res.flushHeaders === "function") {
    res.flushHeaders();
  }
}

export function writeSseEvent(
  res: ApiResponse,
  event: string,
  data: unknown
): void {
  res.write(`event: ${event}\ndata: ${JSON.stringify(data)}\n\n`);
}

export function sanitizeErrorMessage(raw: unknown): string {
  const msg = raw instanceof Error ? raw.message : String(raw ?? "Unknown error");
  // Redact any accidental key-like patterns (Groq gsk_, Google AIza, Bearer tokens)
  return msg
    .replace(/gsk_[a-zA-Z0-9_-]+/g, "[REDACTED]")
    .replace(/AIza[a-zA-Z0-9_-]{20,}/g, "[REDACTED]")
    .replace(/Bearer\s+[a-zA-Z0-9._-]+/gi, "Bearer [REDACTED]")
    .slice(0, 320);
}
