# AddyAssist

**Dual-Platform Personal AI Agent — Native Android APK + Responsive Web PWA + Vercel Serverless Backend**

AddyAssist gives you one unified personal AI assistant across your Android phone and any modern browser, backed by a single secure Vercel serverless backend with **Groq** and **Google Gemini** switching, voice interaction, local tasks & approved memory, and **10 keyless live public APIs**.

> **Current Status:** **v1.0.0 — Full Stack Implemented**  
> Vercel backend (`api/`), Web PWA (`web/`), Native Android App (`app/`), and GitHub Actions APK workflow (`.github/workflows/android-build.yml`) are built and ready to deploy.  
> See [`docs/PROJECT_STATE.md`](./docs/PROJECT_STATE.md) for verified build/test status and honest limitations.

---

## Key Capabilities
- **Dual AI Providers (Server-Side Keys Only):** Switch between **Groq** (`openai/gpt-oss-120b` default) and **Google Gemini** (`gemini-3.5-flash-lite` default), test live connections, and never silently fall back on errors.
- **Shared Personality Across Platforms:** Both Android and Web use the exact same modular prompt ([`app/src/main/assets/addyassist_system_prompt.txt`](./app/src/main/assets/addyassist_system_prompt.txt)) supporting English, Hindi, and Hinglish.
- **10 Keyless Public APIs Built In:** Live Weather (Open-Meteo), Wikipedia summaries, Free Dictionary, ECB Currency Rates (Frankfurter), Hacker News tech stories, CoinGecko Crypto prices, REST Countries, Public Holidays (Nager.Date), Open Library Books, and Advice Slip — usable directly in **Live Hub** and auto-grounded in AI chat.
- **Responsive PWA Web App:** Installable, SSE streaming chat with Stop/Regenerate/Copy, safe pure-React Markdown renderer, Web Speech API voice call modal, tasks, and approved memory.
- **Native Android APK:** Kotlin + Jetpack Compose + Material 3 + Room v1 + Hilt + native `SpeechRecognizer`/`TextToSpeech` + `AlarmManager` notifications + Android Keystore AES-256-GCM access token storage + offline `LocalDemoProvider`.
- **Automated CI:** GitHub Actions verifies the backend & web PWA and uploads downloadable `AddyAssist-debug-apk` artifacts with zero API keys required.

---

## Documentation Index

| Document | Purpose |
| :--- | :--- |
| [`docs/PROJECT_STATE.md`](./docs/PROJECT_STATE.md) | Live source of truth for completed work, tests, and limits |
| [`docs/VERCEL_DEPLOYMENT.md`](./docs/VERCEL_DEPLOYMENT.md) | Step-by-step Vercel deploy, env vars, API reference, troubleshooting |
| [`docs/WEB_ARCHITECTURE.md`](./docs/WEB_ARCHITECTURE.md) | Mermaid architecture diagram & web PWA design |
| [`docs/ANDROID_BACKEND_CONNECTION.md`](./docs/ANDROID_BACKEND_CONNECTION.md) | Connecting the Android APK to your Vercel backend |
| [`docs/AI_BRAIN.md`](./docs/AI_BRAIN.md) | Full behavioral, personality, multilingual & safety spec |
| [`docs/AI_PROVIDER_INTEGRATION.md`](./docs/AI_PROVIDER_INTEGRATION.md) | Groq & Gemini integration contract |
| [`docs/SECURITY.md`](./docs/SECURITY.md) | Security architecture, auth model & controls checklist |
| [`docs/PRIVACY_POLICY.md`](./docs/PRIVACY_POLICY.md) | Accurate privacy behavior across Android, Web & API |
| [`docs/KNOWN_LIMITATIONS.md`](./docs/KNOWN_LIMITATIONS.md) | Honest limitations (serverless rate limits, live keys, OEM voice) |
| [`docs/BUILD_GUIDE.md`](./docs/BUILD_GUIDE.md) | Local & GitHub Actions build instructions |
| [`docs/CHANGELOG.md`](./docs/CHANGELOG.md) | Versioned change history |
