import assert from "node:assert/strict";
import { createServer, type IncomingMessage, type ServerResponse } from "node:http";
import { after, before, describe, it } from "node:test";
import healthHandler from "../api/health.js";
import providersHandler from "../api/providers.js";
import testProviderHandler from "../api/providers/test.js";
import authSessionHandler from "../api/auth/session.js";
import chatHandler from "../api/chat.js";
import voiceHandler from "../api/voice.js";
import tasksHandler from "../api/tasks.js";
import toolsHandler from "../api/tools.js";
import { sanitizeErrorMessage } from "../api/_lib/http.js";
import { resolveModelForProvider } from "../api/_lib/config.js";
import { stripMarkdownForSpeech } from "../api/_lib/validation.js";

let baseUrl = "";
const server = createServer(async (req: IncomingMessage, res: ServerResponse) => {
  const path = (req.url ?? "/").split("?")[0];
  try {
    if (path === "/api/health") return await healthHandler(req, res);
    if (path === "/api/providers") return await providersHandler(req, res);
    if (path === "/api/providers/test") return await testProviderHandler(req, res);
    if (path === "/api/auth/session") return await authSessionHandler(req, res);
    if (path === "/api/chat") return await chatHandler(req, res);
    if (path === "/api/voice") return await voiceHandler(req, res);
    if (path === "/api/tasks") return await tasksHandler(req, res);
    if (path === "/api/tools") return await toolsHandler(req, res);
    res.statusCode = 404;
    res.end(JSON.stringify({ ok: false, error: "Not found" }));
  } catch (err) {
    res.statusCode = 500;
    res.end(JSON.stringify({ ok: false, error: String(err) }));
  }
});

before(async () => {
  delete process.env.GROQ_API_KEY;
  delete process.env.GEMINI_API_KEY;
  delete process.env.ADDYASSIST_ACCESS_TOKEN;
  await new Promise<void>((resolve) => server.listen(0, "127.0.0.1", () => resolve()));
  const addr = server.address();
  if (addr && typeof addr === "object") {
    baseUrl = `http://127.0.0.1:${addr.port}`;
  }
});

after(async () => {
  await new Promise<void>((resolve) => server.close(() => resolve()));
});

describe("AddyAssist Serverless API", () => {
  it("GET /api/health reports real status, prompt sections, and tool count", async () => {
    const res = await fetch(`${baseUrl}/api/health`);
    assert.equal(res.status, 200);
    const json = (await res.json()) as Record<string, unknown>;
    assert.equal(json.ok, true);
    assert.equal(json.configuredProviders, 0);
    assert.equal(json.authRequired, false);
    assert.ok((json.promptSectionsLoaded as number) >= 6);
    assert.equal(json.publicToolsAvailable, 10);
  });

  it("GET /api/providers returns clean Normal and Pro modes without exposing vendor names", async () => {
    const res = await fetch(`${baseUrl}/api/providers`);
    assert.equal(res.status, 200);
    const json = (await res.json()) as {
      modes: Array<{ mode: string; label: string; available: boolean }>;
    };
    const normal = json.modes.find((m) => m.mode === "normal");
    const pro = json.modes.find((m) => m.mode === "pro");
    assert.equal(normal?.label, "Normal");
    assert.equal(normal?.available, false);
    assert.equal(pro?.label, "Pro");
    assert.equal(pro?.available, false);
    assert.ok(!JSON.stringify(json).includes("gpt-oss"));
    assert.ok(!JSON.stringify(json).includes("gemini-3.5"));
  });

  it("resolveModelForProvider rejects cross-provider mismatches", () => {
    const bad1 = resolveModelForProvider("groq", "gemini-3.5-flash-lite");
    assert.equal(bad1.ok, false);
    const bad2 = resolveModelForProvider("gemini", "openai/gpt-oss-120b");
    assert.equal(bad2.ok, false);
    const good = resolveModelForProvider("groq", "openai/gpt-oss-20b");
    assert.equal(good.ok, true);
  });

  it("POST /api/providers/test reports 503 cleanly when API key is missing", async () => {
    const res = await fetch(`${baseUrl}/api/providers/test`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ provider: "groq" }),
    });
    assert.equal(res.status, 503);
    const json = (await res.json()) as { ok: boolean; errorCode: string };
    assert.equal(json.ok, false);
    assert.equal(json.errorCode, "PROVIDER_NOT_CONFIGURED");
  });

  it("POST /api/chat validates empty payload and missing provider key honestly", async () => {
    const badRes = await fetch(`${baseUrl}/api/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ provider: "gemini", messages: [] }),
    });
    assert.equal(badRes.status, 400);

    const noKeyRes = await fetch(`${baseUrl}/api/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        provider: "gemini",
        enablePublicTools: false,
        messages: [{ role: "user", content: "Hello" }],
      }),
    });
    assert.equal(noKeyRes.status, 503);
    const json = (await noKeyRes.json()) as { error: { code: string } };
    assert.equal(json.error.code, "PROVIDER_NOT_CONFIGURED");
  });

  it("POST /api/tasks extracts structured English & Hinglish tasks offline", async () => {
    const res = await fetch(`${baseUrl}/api/tasks`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        text: "Remind me tomorrow at 10:30 AM to review urgent cybersecurity research",
        useAi: false,
      }),
    });
    assert.equal(res.status, 200);
    const json = (await res.json()) as {
      ok: boolean;
      task: { priority: string; category: string; dueIso: string | null };
    };
    assert.equal(json.ok, true);
    assert.equal(json.task.priority, "URGENT");
    assert.equal(json.task.category, "SECURITY");
    assert.ok(json.task.dueIso !== null);
  });

  it("GET /api/tools returns catalog and rejects unknown tools", async () => {
    const listRes = await fetch(`${baseUrl}/api/tools`);
    assert.equal(listRes.status, 200);
    const listJson = (await listRes.json()) as { tools: unknown[] };
    assert.equal(listJson.tools.length, 10);

    const badRes = await fetch(`${baseUrl}/api/tools?tool=ssrf_evil`);
    assert.equal(badRes.status, 400);
  });

  it("enforces token auth and signed HttpOnly session cookie when ADDYASSIST_ACCESS_TOKEN is set", async () => {
    process.env.ADDYASSIST_ACCESS_TOKEN = "test-secret-token-12345";
    try {
      const denied = await fetch(`${baseUrl}/api/chat`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ messages: [{ role: "user", content: "Hi" }] }),
      });
      assert.equal(denied.status, 401);

      const badLogin = await fetch(`${baseUrl}/api/auth/session`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token: "wrong" }),
      });
      assert.equal(badLogin.status, 401);

      const okLogin = await fetch(`${baseUrl}/api/auth/session`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token: "test-secret-token-12345" }),
      });
      assert.equal(okLogin.status, 200);
      const setCookie = okLogin.headers.get("set-cookie") ?? "";
      assert.ok(setCookie.includes("HttpOnly"));
      const cookiePair = setCookie.split(";")[0];

      const statusRes = await fetch(`${baseUrl}/api/auth/session`, {
        headers: { Cookie: cookiePair },
      });
      const statusJson = (await statusRes.json()) as { authenticated: boolean; method: string };
      assert.equal(statusJson.authenticated, true);
      assert.equal(statusJson.method, "cookie");

      const bearerRes = await fetch(`${baseUrl}/api/voice`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: "Bearer test-secret-token-12345",
        },
        body: JSON.stringify({
          enablePublicTools: false,
          messages: [{ role: "user", content: "Ping" }],
        }),
      });
      // Passes auth, fails honestly with 503 because provider key is not configured
      assert.equal(bearerRes.status, 503);
    } finally {
      delete process.env.ADDYASSIST_ACCESS_TOKEN;
    }
  });

  it("sanitizes secrets from error messages and strips markdown for speech", () => {
    const leaked = "Invalid key gsk_abc123XYZ and AIzaSyFakeKeyValue1234567890 with Bearer secret.tok";
    const cleaned = sanitizeErrorMessage(leaked);
    assert.ok(!cleaned.includes("gsk_abc123XYZ"));
    assert.ok(!cleaned.includes("AIzaSyFakeKeyValue"));
    assert.ok(!cleaned.includes("secret.tok"));

    const spoken = stripMarkdownForSpeech("## Hello **Addy**\n```js\nconst x = 1;\n```");
    assert.ok(!spoken.includes("**"));
    assert.ok(!spoken.includes("##"));
    assert.ok(spoken.includes("Hello Addy"));
  });
});
