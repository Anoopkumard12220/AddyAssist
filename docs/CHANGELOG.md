# Changelog

All notable changes to **AddyAssist** will be documented in this file.

## [1.0.0] — 2026-12-26
### Added
- **Vercel Serverless Backend (`api/`):** `GET /api/health`, `GET /api/providers`, `POST /api/providers/test`, `GET/POST/DELETE /api/auth/session`, `POST /api/chat` (SSE streaming + JSON), `POST /api/voice`, `POST /api/tasks` (AI + English/Hinglish heuristic), and `GET/POST /api/tools`.
- **Dual AI Providers (Server-Side Only):** Official Groq (`openai/gpt-oss-120b` default) and Google Gemini (`gemini-3.5-flash-lite` default) REST/SSE integrations with cross-provider model validation, redacted error handling, and zero silent fallback.
- **10 Keyless Public APIs:** Open-Meteo weather/forecast, Wikipedia, Free Dictionary, Frankfurter ECB FX, Hacker News, CoinGecko crypto, REST Countries, Nager.Date holidays, Open Library books, and Advice Slip—plus automatic live context grounding inside `/api/chat`.
- **Responsive Web PWA (`web/`):** React + Vite + Tailwind v4 app with streaming chat (Stop/Regenerate/Copy/Markdown/code blocks), Live Public API Hub, Web Speech API voice overlay, tasks, memory, settings, HttpOnly cookie auth, `manifest.webmanifest`, and safe app-shell-only `sw.js`.
- **Android App Upgrade (`app/` v1.0.0):** Full Room-backed `ChatScreen` (Demo/Groq/Gemini switching + SSE streaming), native `VoiceCallScreen` (`SpeechRecognizer` + `TextToSpeech` + `RECORD_AUDIO`), `TasksScreen` (`AlarmManager` reminders + `POST_NOTIFICATIONS`), `MemoryScreen`, `LiveHubScreen`, `SecretStorage` (Android Keystore AES-256-GCM), `AddyBackendClient` (HTTPS-only), and upgraded `SettingsScreen` with Vercel URL & live connection tests.
- **Deployment & CI:** `vercel.json`, `.env.example`, and `.github/workflows/android-build.yml` (verifies API/Web + builds/uploads `AddyAssist-debug-apk` without API keys).
- **Documentation:** Added `docs/WEB_ARCHITECTURE.md`, `docs/VERCEL_DEPLOYMENT.md`, `docs/ANDROID_BACKEND_CONNECTION.md` and updated `README.md`, `SECURITY.md`, `KNOWN_LIMITATIONS.md`, and `PROJECT_STATE.md`.

## [0.1.0-phase1] — 2026-12-26
### Added
- Gradle Kotlin DSL project scaffold (`libs.versions.toml`, Gradle `8.9` wrapper, `app/build.gradle.kts`, `.gitignore`).
- Least-privilege `AndroidManifest.xml` (zero dangerous permissions, `allowBackup="false"`, backup exclusion rules).
- Material 3 light/dark/system design system (Mineral Teal / Warm Alabaster / Obsidian Slate), custom adaptive vector icon, Android 12+ splash screen.
- Room `AddyDatabase` v1 with all 7 tables, foreign keys, indices, safe enum `TypeConverters`, DAOs, and exported schema (`1.json`).
- DataStore Preferences wrapper (`UserPreferencesDataStore`), Hilt DI modules, repositories, and `TimeProvider`.
- Onboarding flow, Navigation Compose shell (Home, Chat, Tasks, Memory, Voice, Settings, Profile), Dashboard with live DB counts, Settings with real persistence, Assistant Profile inspecting `addyassist_system_prompt.txt`, and honest phase foundation views.
- Unit tests (`Phase1FoundationTest`, 4/4 passing) and verified debug APK build (`app-debug.apk`, 18 MB).

## [0.0.0-phase0] — 2026-12-26
### Added
- Completed Phase 0 repository and toolchain audit (empty repo on `main`, OpenJDK 21, Gradle 8.8, Android SDK 34/35/36).
- Master architecture specification (`docs/PROJECT_ARCHITECTURE.md`).
- Comprehensive AI Brain behavioral specification (`docs/AI_BRAIN.md`) and modular runtime system prompt asset (`app/src/main/assets/addyassist_system_prompt.txt`).
- Technical specifications: `docs/DATABASE_SCHEMA.md`, `docs/VOICE_ARCHITECTURE.md`, `docs/AI_PROVIDER_INTEGRATION.md`.
- Governance & documentation: `docs/DEVELOPMENT_ROADMAP.md`, `docs/PRIVACY_POLICY.md`, `docs/SECURITY.md`, `docs/TERMS_OF_USE.md`, `docs/BUILD_GUIDE.md`, `docs/KNOWN_LIMITATIONS.md`, `docs/PROJECT_STATE.md`, and `README.md`.
