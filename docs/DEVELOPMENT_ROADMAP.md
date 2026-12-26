# AddyAssist — Development Roadmap

Development follows a **strict phased workflow**. Each phase must be completed, verified, and recorded in [`PROJECT_STATE.md`](./PROJECT_STATE.md) before starting the next phase.

| Phase | Name | Scope | Status |
| :--- | :--- | :--- | :--- |
| **Phase 0** | Repository Audit & Master Architecture | Audit repo & toolchain, master architecture, modular `AI_BRAIN.md`, runtime system prompt asset, database/voice/provider/security/legal/build docs, `PROJECT_STATE.md` | **Completed** |
| **Phase 1** | Application Foundation | Gradle Kotlin DSL + Version Catalog + Wrapper, `:app` scaffold, Material 3 design system (light/dark), custom app icon & splash screen, onboarding, navigation shell, Dashboard, Settings foundation, Room `AddyDatabase` v1 & DataStore setup | **Completed** |
| **Phase 2** | Chat System | Conversation list & management (new/rename/delete/clear/pin), chat timeline with bubbles/timestamps/copy/regenerate/auto-scroll/loading/error/empty states, pure-Compose Markdown & code blocks, `AiProvider` streaming abstraction, `LocalDemoProvider` (clearly labeled), Room persistence | Pending |
| **Phase 3** | Voice System | Dedicated in-app Voice Call UI & incoming-call-style screen, `VoiceSessionManager` independent of `AiProvider`, Android `SpeechRecognizer` & `TextToSpeech` integration, mute/unmute, duration timer, live transcript & chat handoff, `RECORD_AUDIO` runtime permission & fallback handling, `voice_sessions` DB persistence | Pending |
| **Phase 4** | Memory & Task Engine | Room-backed curated memory manager (add/edit/delete/search/categorize/archive, strict separation from chat), local task & reminder engine (create/edit/complete/delete, prioritization, relative date parsing for common phrases), `AlarmManager` + `WorkManager` + notification channels (`POST_NOTIFICATIONS`), n8n `AutomationConnector` interface stub | Pending |
| **Phase 5** | AI Brain Integration Foundation | `SystemPromptLoader` parsing `[[SECTION:...]]` markers from `addyassist_system_prompt.txt`, `ContextBuilder` with token budget & XML data delimiters, `MemoryRetriever`, `ToolRegistry` with risk-gated confirmation policy, `SecretStorage` (Android Keystore AES-256-GCM), `GroqAiProvider` design/adapter skeleton ready for user API key (no key required) | Pending |
| **Phase 6** | Quality & Security | Unit & repository tests, Room schema migration test suite, Compose UI smoke tests, coroutine/lifecycle/memory leak review, Android permission & privacy audit, accessibility & responsive layout polish, performance profiling | Pending |
| **Phase 7** | Release & Automation | `.github/workflows/android-build.yml` CI workflow (JDK 21, Gradle cache, unit tests, debug APK build, artifact upload), final build verification, APK download guide updates, release readiness audit | Pending |

## Post-v1 Expansion Roadmap (Future Milestones)
These require external user accounts, API keys, or infrastructure and are intentionally excluded from offline v1:
- Live **Groq API** streaming chat & tool calling using user-supplied Keystore-stored API key.
- Additional LLM providers (OpenRouter, Gemini, Anthropic, self-hosted Ollama/LAN endpoints).
- Optional **n8n** webhook workflow execution with explicit confirmation prompts.
- Optional **Supabase** encrypted cloud sync & cross-device memory backup.
- Cloud/realtime streaming voice (Whisper STT, neural TTS, low-latency barge-in).
- Home-screen widgets & quick-capture Android shortcuts.
