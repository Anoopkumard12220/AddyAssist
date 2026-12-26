# AddyAssist — Security Architecture & Policy

**Version:** 1.0.0

---

## 1. Implemented Security Controls
- [x] **Zero Provider Secrets in Clients:** `GROQ_API_KEY` and `GEMINI_API_KEY` exist exclusively in Vercel server-side environment variables—never in Vite frontend bundles, `localStorage`, APK assets, `BuildConfig`, or Git.
- [x] **Optional Backend Access Control:** When `ADDYASSIST_ACCESS_TOKEN` is set in Vercel, `/api/chat`, `/api/voice`, `/api/tasks`, and `/api/providers/test` enforce constant-time (`crypto.timingSafeEqual`) token verification via HMAC-signed `HttpOnly; SameSite=Lax` (`Secure` on HTTPS) session cookies on Web or `Authorization: Bearer` headers on Android.
- [x] **Android Keystore AES-256-GCM:** [`SecretStorage.kt`](../app/src/main/java/com/addyassist/app/core/security/SecretStorage.kt) encrypts the optional Android backend access token using the hardware-backed Android Keystore where available.
- [x] **HTTPS-Only Android Networking:** `android:usesCleartextTraffic="false"` in `AndroidManifest.xml` and strict `https://` URL validation in `AddyBackendClient.kt`.
- [x] **Safe Backup Exclusion:** `android:allowBackup="false"` plus `backup_rules.xml` and `data_extraction_rules.xml`.
- [x] **XSS-Safe Markdown Rendering:** Pure React (`MarkdownView.tsx`) on Web (zero `dangerouslySetInnerHTML`) and native Compose on Android (zero `WebView`).
- [x] **SSRF-Safe Public API Proxy:** `/api/tools` allows only 10 hardcoded HTTPS public API handlers with strict allowlisting, input length limits, and request timeouts.
- [x] **Safe Service Worker:** `web/public/sw.js` caches only static app-shell assets and explicitly bypasses `/api/*` and cross-origin requests.
- [x] **Error Secret Redaction:** `sanitizeErrorMessage()` strips `gsk_*`, `AIza*`, and `Bearer *` tokens from error strings before returning them to clients.
- [x] **Rate Limiting & Payload Caps:** Sliding-window per-IP rate limiting (`RATE_LIMIT_PER_MINUTE`) and strict JSON body/message size limits on all mutating endpoints.
- [x] **HTTP Security Headers:** `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, and `Permissions-Policy` set in `vercel.json` and API handlers.
- [x] **Least-Privilege Android Permissions:** Only `INTERNET`, `RECORD_AUDIO` (runtime, voice only), and `POST_NOTIFICATIONS` (runtime on Android 13+, reminders only).
- [x] **Secret Scan Verified:** Zero real API keys committed in repository (only a synthetic test string in `tests/api.test.ts` validating redaction).

## 2. Important Honest Limitations
- **Open Preview Mode Warning:** If `ADDYASSIST_ACCESS_TOKEN` is left unset in Vercel, protected endpoints remain accessible behind IP rate limiting (UI and `/api/health` explicitly display a warning). **Always set `ADDYASSIST_ACCESS_TOKEN` for public production use.**
- **In-Memory Serverless Rate Limiter:** Rate-limit buckets reside in warm serverless instance memory; for strict distributed global enforcement across scaled Vercel regions, back `rateLimit.ts` with Upstash Redis / Vercel KV.
- **No SQLCipher Encryption on Local Room DB:** Relies on Android app-sandbox isolation and device OS file-based encryption (FBE).
- **No Multi-User Account Database:** v1 uses a single-owner access-token model suitable for a personal AI agent. Multi-user auth (e.g., Supabase Auth / OAuth) is a future enhancement.
