# AddyAssist — AI Provider Integration

**Version:** 1.0.0  
**Providers Supported:** Groq (`api/providers.ts`), Google Gemini (`api/providers.ts`), and offline `LocalDemoProvider` (Android only).

## 1. Verified Default Model IDs (December 2026 Official Docs)
| Provider | Env Key | Model Env Var | Default Model | Verified Alternatives | Official Docs |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Groq** | `GROQ_API_KEY` | `GROQ_MODEL` | `openai/gpt-oss-120b` | `openai/gpt-oss-20b`, `qwen/qwen3.6-27b` | https://console.groq.com/docs/models |
| **Google Gemini** | `GEMINI_API_KEY` | `GEMINI_MODEL` | `gemini-3.5-flash-lite` | `gemini-3.8-flash`, `gemini-helium` | https://aistudio.google.com/docs/models |

> **Why not `llama-3.3-70b-versatile` or `gemini-2.5-pro`?** Both were deprecated on free/developer tiers in 2026 per official provider deprecation schedules. You can still override either via `GROQ_MODEL` / `GEMINI_MODEL` in Vercel if your account has enterprise access.

## 2. How to Change Models
1. Open **Vercel Dashboard → Project Settings → Environment Variables**.
2. Set `GROQ_MODEL` or `GEMINI_MODEL` to any supported model ID.
3. Redeploy. Both Web and Android automatically reflect the updated model via `GET /api/providers`.

## 3. Cross-Provider Safety & No Silent Fallback
- `resolveModelForProvider()` rejects obvious mismatches (e.g., passing `gemini-*` to Groq or `openai/*` to Gemini).
- API keys are never exposed in frontend code, APK assets, `BuildConfig`, or error responses (`sanitizeErrorMessage()`).
- If the active provider fails (missing key, invalid key, rate limit, timeout), AddyAssist surfaces the exact error and **never silently switches providers**.
