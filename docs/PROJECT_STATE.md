# AddyAssist — Project State (Source of Truth)

```text
CURRENT VERSION: 1.0.0
STATUS: ALL PHASES IMPLEMENTED & BUILD-VERIFIED (LIVE PROVIDER KEYS PENDING USER VERCEL SETUP)
PLATFORMS: Android APK + Responsive Web PWA + Vercel Serverless Backend
```

---

## 1. Completed Features
- **Vercel Serverless Backend (`api/`):**
  - `GET /api/health` — Live service health, runtime, prompt sections count, auth status, provider count.
  - `GET /api/providers` — Groq & Google Gemini metadata and verified active default model IDs.
  - `POST /api/providers/test` — Live connectivity ping with latency & error details.
  - `GET/POST/DELETE /api/auth/session` — Constant-time `ADDYASSIST_ACCESS_TOKEN` auth issuing HMAC-signed `HttpOnly; SameSite=Lax` (`Secure` on HTTPS) session cookies.
  - `POST /api/chat` — SSE streaming & JSON modes, dual Groq/Gemini routing without silent fallback, shared `addyassist_system_prompt.txt`, automatic live public-API grounding.
  - `POST /api/voice` — Voice-optimized concise non-markdown replies (`reply` + `spokenText`).
  - `POST /api/tasks` — English/Hindi/Hinglish task extraction (heuristic & AI modes).
  - `GET/POST /api/tools` — Allowlisted proxy for **10 keyless public APIs** (Open-Meteo weather/forecast, Wikipedia, Free Dictionary, Frankfurter ECB FX, Hacker News, CoinGecko crypto, REST Countries, Nager.Date holidays, Open Library books, Advice Slip).
  - Sliding-window rate limiting (`rateLimit.ts`), strict request validation, CORS handling, error secret redaction (`sanitizeErrorMessage`).
- **Responsive Web PWA (`web/`):**
  - React 18 + TypeScript + Vite 6 + Tailwind v4 preserving the AddyAssist Mineral Teal identity (light/dark/system).
  - Multi-conversation sidebar (new, rename, clear, delete), SSE streaming chat with Stop/Regenerate/Copy/source badges, safe pure-React Markdown & code block renderer.
  - Interactive **Live Knowledge Hub** for all 10 public APIs with one-click *"Ask Addy about this"*.
  - In-app **Voice Overlay** using Web Speech API (`SpeechRecognition` + `speechSynthesis`) with browser capability warning & typed fallback.
  - **Tasks** (natural-language AI/heuristic extraction) and **Approved Memory** (strictly separated from chat history).
  - **Settings & Auth Modal** with Groq/Gemini switcher, Test Connection, and HttpOnly cookie login.
  - Installable PWA (`manifest.webmanifest`, SVG icon, safe app-shell-only `sw.js`).
- **Native Android Application (`app/`, `v1.0.0`, `versionCode = 2`):**
  - Room `AddyDatabase` v1 (7 tables, exported schema), DataStore Preferences, Hilt DI, Material 3 design system, onboarding, splash screen, custom adaptive icon.
  - Full **ChatScreen** (Room persistence, thread sheet, clear/delete, Copy/Regenerate/Stop, Demo/Groq/Gemini switching, SSE streaming to Vercel backend).
  - Native **VoiceCallScreen** (`SpeechRecognizer` + `TextToSpeech`, `RECORD_AUDIO` runtime permission, timer, mute, typed fallback, `voice_sessions` DB persistence).
  - **TasksScreen** (Room CRUD, English/Hinglish extraction via `/api/tasks` or local heuristic, `AlarmManager` + `NotificationCompat` + `POST_NOTIFICATIONS`).
  - **MemoryScreen** (categorized long-term memories, pin, search, delete).
  - **LiveHubScreen** (all 10 keyless public APIs via Vercel `/api/tools`).
  - **SecretStorage** (Android Keystore AES-256-GCM for optional access token), HTTPS-only `AddyBackendClient` (`usesCleartextTraffic="false"`), upgraded **SettingsScreen** (Vercel URL, Keystore token, Test Backend & Test Provider).
- **Deployment & CI:**
  - `vercel.json`, `.env.example`, `package.json`, `tsconfig.json`.
  - `.github/workflows/android-build.yml` (verifies API/Web + runs Android tests + builds & uploads `AddyAssist-debug-apk` without requiring API keys).

## 2. Verified Build & Test Results
| Check | Command | Result |
| :--- | :--- | :--- |
| Backend TypeScript check | `npm run typecheck:api` | **PASSED** (0 errors) |
| Backend HTTP API test suite | `npm run test:api` | **PASSED** (9/9 tests, 0 failures) |
| Web TypeScript check | `npm run typecheck:web` | **PASSED** (0 errors) |
| Web production PWA build | `npm run build:web` | **PASSED** (3.13s, `dist/` built: 64.4 kB gzipped JS) |
| Android unit tests + APK build | `./gradlew testDebugUnitTest assembleDebug` | **PASSED** (51s, `app-debug.apk` generated) |
| Secret scan | `rg` across repo | **CLEAN** (0 real credentials; only fake test string in `tests/api.test.ts`) |
| Live public API smoke test | `api.frankfurter.app` (`USD→INR`) | **PASSED** (`{"amount":1,"base":"USD","date":"2026-12-24","rates":{"INR":92.89}}`) |

## 3. Not Live-Tested (Requires User Deployment & Keys)
- **Groq live inference** (`GROQ_API_KEY`) — implemented against official API (`openai/gpt-oss-120b` default); not live-tested without user key.
- **Google Gemini live inference** (`GEMINI_API_KEY`) — implemented against official `v1beta` REST/SSE API (`gemini-3.5-flash-lite` default); not live-tested without user key.
- **Android runtime UI / mic / notifications** — compiled and unit-tested on headless Linux VM; spot-check on an Android device after installing the APK.

## 4. Next Steps for User
1. Push repository to GitHub (`Anoopkumard12220/AddyAssist`) → GitHub Actions automatically builds and publishes `AddyAssist-debug-apk`.
2. Import repo in Vercel → add `GROQ_API_KEY`, `GEMINI_API_KEY`, and `ADDYASSIST_ACCESS_TOKEN` → click **Deploy**.
3. Open your live Vercel URL on browser, and enter the same HTTPS URL (and token) in Android **Settings → Backend & AI providers**.
