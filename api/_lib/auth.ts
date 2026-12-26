import { createHmac, timingSafeEqual } from "node:crypto";
import type { ApiRequest, ApiResponse } from "./http.js";

const SESSION_COOKIE_NAME = "addyassist_session";
const SESSION_TTL_SECONDS = 60 * 60 * 24 * 7; // 7 days

export function getConfiguredAccessToken(): string | null {
  const token = process.env.ADDYASSIST_ACCESS_TOKEN?.trim();
  return token && token.length > 0 ? token : null;
}

export function isAuthRequired(): boolean {
  return getConfiguredAccessToken() !== null;
}

function getSigningSecret(): string {
  const explicit = process.env.ADDYASSIST_SESSION_SECRET?.trim();
  if (explicit) return explicit;
  const token = getConfiguredAccessToken() ?? "addyassist-dev";
  return createHmac("sha256", "addyassist-session-key-derivation")
    .update(token)
    .digest("hex");
}

export function safeTokenEquals(a: string, b: string): boolean {
  const bufA = Buffer.from(a, "utf8");
  const bufB = Buffer.from(b, "utf8");
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

export function createSessionCookieValue(): string {
  const exp = Math.floor(Date.now() / 1000) + SESSION_TTL_SECONDS;
  const payload = Buffer.from(JSON.stringify({ exp, v: 1 })).toString("base64url");
  const sig = createHmac("sha256", getSigningSecret())
    .update(payload)
    .digest("base64url");
  return `${payload}.${sig}`;
}

export function verifySessionCookieValue(cookieVal: string): boolean {
  const parts = cookieVal.split(".");
  if (parts.length !== 2) return false;
  const [payload, sig] = parts;
  if (!payload || !sig) return false;

  const expectedSig = createHmac("sha256", getSigningSecret())
    .update(payload)
    .digest("base64url");
  if (!safeTokenEquals(sig, expectedSig)) return false;

  try {
    const parsed = JSON.parse(Buffer.from(payload, "base64url").toString("utf8")) as {
      exp?: number;
    };
    return typeof parsed.exp === "number" && parsed.exp > Math.floor(Date.now() / 1000);
  } catch {
    return false;
  }
}

export function parseCookieHeader(header: string | undefined): Record<string, string> {
  const cookies: Record<string, string> = {};
  if (!header) return cookies;
  for (const part of header.split(";")) {
    const idx = part.indexOf("=");
    if (idx === -1) continue;
    const key = part.slice(0, idx).trim();
    const value = part.slice(idx + 1).trim();
    if (key) cookies[key] = decodeURIComponent(value);
  }
  return cookies;
}

export function setSessionCookie(req: ApiRequest, res: ApiResponse, token: string): void {
  const proto = (req.headers["x-forwarded-proto"] as string) || "";
  const isHttps = proto === "https" || process.env.NODE_ENV === "production";
  const attrs = [
    `${SESSION_COOKIE_NAME}=${encodeURIComponent(token)}`,
    `Max-Age=${SESSION_TTL_SECONDS}`,
    "Path=/",
    "HttpOnly",
    "SameSite=Lax",
  ];
  if (isHttps) attrs.push("Secure");
  res.setHeader("Set-Cookie", attrs.join("; "));
}

export function clearSessionCookie(res: ApiResponse): void {
  res.setHeader(
    "Set-Cookie",
    `${SESSION_COOKIE_NAME}=; Max-Age=0; Path=/; HttpOnly; SameSite=Lax`
  );
}

export interface AuthCheckResult {
  authenticated: boolean;
  authRequired: boolean;
  method: "bearer" | "cookie" | "open_preview" | "none";
}

export function checkRequestAuth(req: ApiRequest): AuthCheckResult {
  const requiredToken = getConfiguredAccessToken();
  if (!requiredToken) {
    return {
      authenticated: true,
      authRequired: false,
      method: "open_preview",
    };
  }

  const authHeader = req.headers.authorization;
  if (authHeader && authHeader.toLowerCase().startsWith("bearer ")) {
    const candidate = authHeader.slice(7).trim();
    if (candidate && safeTokenEquals(candidate, requiredToken)) {
      return { authenticated: true, authRequired: true, method: "bearer" };
    }
  }

  const cookies = parseCookieHeader(req.headers.cookie);
  const sessionCookie = cookies[SESSION_COOKIE_NAME];
  if (sessionCookie && verifySessionCookieValue(sessionCookie)) {
    return { authenticated: true, authRequired: true, method: "cookie" };
  }

  return { authenticated: false, authRequired: true, method: "none" };
}
