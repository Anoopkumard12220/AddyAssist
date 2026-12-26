# AddyAssist — Vercel Deployment Guide

Deploy both the **AddyAssist Web PWA** and **Unified Serverless Backend** from this single repository in minutes.

---

## 1. Quick Deployment Steps
1. Push this repository to GitHub (`Anoopkumard12220/AddyAssist`).
2. Sign in to [Vercel](https://vercel.com/) → **Add New → Project**.
3. Import `Anoopkumard12220/AddyAssist`.
4. Leave **Root Directory** as `./` — Vercel automatically detects `vercel.json`:
   - Install command: `npm install && npm --prefix web install`
   - Build command: `npm --prefix web run build`
   - Output directory: `web/dist`
   - Serverless API routes: `api/**/*.ts`
5. Add **Environment Variables** under **Project Settings → Environment Variables** (see table below).
6. Click **Deploy**.
7. Verify `https://<your-project>.vercel.app/api/health` returns `{"ok": true, ...}`.

---

## 2. Environment Variables Reference

| Variable | Required | Default | Description |
| :--- | :---: | :--- | :--- |
| `GROQ_API_KEY` | For Groq | *(none)* | Secret key from Groq Console (`https://console.groq.com/keys`). Never expose to frontend/APK. |
| `GROQ_MODEL` | No | `openai/gpt-oss-120b` | Model override for Groq. Verified active alternatives: `openai/gpt-oss-20b`, `qwen/qwen3.6-27b`. |
| `GEMINI_API_KEY` | For Gemini | *(none)* | Secret key from Google AI Studio (`https://aistudio.google.com/apikey`). Never expose to frontend/APK. |
| `GEMINI_MODEL` | No | `gemini-3.5-flash-lite` | Model override for Gemini. Verified active alternatives: `gemini-3.8-flash`, `gemini-helium`. |
| `DEFAULT_AI_PROVIDER` | No | `groq` (or `gemini` if only Gemini key set) | Default provider when client omits `provider`. |
| `ADDYASSIST_ACCESS_TOKEN` | **Recommended** | *(open preview)* | Strong random secret (e.g., `openssl rand -hex 32`) protecting `/api/chat`, `/api/voice`, `/api/tasks`, and `/api/providers/test`. |
| `ADDYASSIST_SESSION_SECRET` | No | Derived via HMAC | Optional dedicated signing secret for HttpOnly web session cookies. |
| `ALLOWED_ORIGINS` | No | Request origin | Comma-separated CORS allowlist (e.g., `https://addyassist.vercel.app`). |
| `RATE_LIMIT_PER_MINUTE` | No | `30` | Sliding-window request limit per IP/scope per minute. |

> **Security Note:** Always set `ADDYASSIST_ACCESS_TOKEN` before sharing your deployed URL publicly so strangers cannot consume your Groq or Gemini API quota.

---

## 3. API Endpoints Reference

| Method & Path | Auth Required (when token set) | Purpose |
| :--- | :---: | :--- |
| `GET /api/health` | No | Real service health, runtime, prompt sections count, provider configuration status, auth status. |
| `GET /api/providers` | No | Non-secret metadata for Groq & Google Gemini (active model, recommended models, configured flag). |
| `POST /api/providers/test` | Yes | Sends a live ping to `{ provider, model? }` and returns latency & real error details. |
| `GET/POST/DELETE /api/auth/session` | Public | Checks auth status, exchanges `ADDYASSIST_ACCESS_TOKEN` for an `HttpOnly; Secure; SameSite=Lax` cookie, or signs out. |
| `POST /api/chat` | Yes | Chat completion (`stream: true` SSE or JSON) using shared system prompt + optional memories/tasks + automatic public-API grounding. |
| `POST /api/voice` | Yes | Voice-optimized concise reply returning both `reply` and markdown-stripped `spokenText`. |
| `POST /api/tasks` | Yes | Extracts structured task (`title`, `priority`, `category`, `dueIso`) via heuristic or active AI provider. |
| `GET /api/tools` | No | Returns catalog of 10 keyless public APIs. |
| `GET/POST /api/tools` | No | Executes an allowlisted public API (`weather`, `wikipedia`, `dictionary`, `exchange_rate`, `hacker_news`, `crypto`, `country`, `holidays`, `books`, `advice`). |

---

## 4. Troubleshooting
- **503 `PROVIDER_NOT_CONFIGURED`:** The selected provider's API key env var is missing in Vercel. Add it and **redeploy**.
- **401 `INVALID_API_KEY`:** Verify the key in Groq Console / Google AI Studio and ensure no trailing whitespace.
- **401 `UNAUTHORIZED`:** `ADDYASSIST_ACCESS_TOKEN` is enabled. Sign in via Settings on Web or save the token in Android **Settings → Access Token (Keystore)**.
- **400 `MODEL_NOT_FOUND` or mismatch:** Check `GROQ_MODEL` / `GEMINI_MODEL` in Vercel against current provider documentation.
