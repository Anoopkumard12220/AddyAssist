import { getRateLimitPerMinute } from "./config.js";
import type { ApiRequest, ApiResponse } from "./http.js";

interface Bucket {
  timestamps: number[];
}

// Note: In-memory sliding window protects warm Vercel serverless instances.
// For distributed multi-region enforcement, pair with Upstash Redis / Vercel KV.
const buckets = new Map<string, Bucket>();
const WINDOW_MS = 60_000;

export function getClientIdentifier(req: ApiRequest): string {
  const forwarded = req.headers["x-forwarded-for"];
  if (typeof forwarded === "string" && forwarded.trim().length > 0) {
    return forwarded.split(",")[0].trim();
  }
  return req.socket?.remoteAddress ?? "unknown";
}

export function enforceRateLimit(
  req: ApiRequest,
  res: ApiResponse,
  scope = "default"
): { allowed: boolean; retryAfterSeconds: number; remaining: number; limit: number } {
  const limit = getRateLimitPerMinute();
  const now = Date.now();
  const key = `${scope}:${getClientIdentifier(req)}`;

  const existing = buckets.get(key) ?? { timestamps: [] };
  existing.timestamps = existing.timestamps.filter((ts) => now - ts < WINDOW_MS);

  if (buckets.size > 5_000) {
    for (const [k, v] of buckets.entries()) {
      const fresh = v.timestamps.filter((ts) => now - ts < WINDOW_MS);
      if (fresh.length === 0) buckets.delete(k);
      else v.timestamps = fresh;
    }
  }

  if (existing.timestamps.length >= limit) {
    const oldest = existing.timestamps[0] ?? now;
    const retryAfterSeconds = Math.max(1, Math.ceil((WINDOW_MS - (now - oldest)) / 1000));
    res.setHeader("Retry-After", String(retryAfterSeconds));
    res.setHeader("X-RateLimit-Limit", String(limit));
    res.setHeader("X-RateLimit-Remaining", "0");
    return { allowed: false, retryAfterSeconds, remaining: 0, limit };
  }

  existing.timestamps.push(now);
  buckets.set(key, existing);
  const remaining = Math.max(0, limit - existing.timestamps.length);
  res.setHeader("X-RateLimit-Limit", String(limit));
  res.setHeader("X-RateLimit-Remaining", String(remaining));
  return { allowed: true, retryAfterSeconds: 0, remaining, limit };
}
