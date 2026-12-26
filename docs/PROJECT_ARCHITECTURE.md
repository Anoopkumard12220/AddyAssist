# AddyAssist — Master Project Architecture

**Status:** Phase 0 Baseline (Design Complete; Implementation Begins in Phase 1)  
**Platform:** Android (`minSdk 26`, `targetSdk 35`, `compileSdk 35`)  
**Language:** Kotlin 2.0.x + Jetpack Compose + Material 3  
**Package / Application ID:** `com.addyassist.app`  

---

## 1. Architectural Principles

1. **Local-First & Offline-Capable:** Every core workflow—chat history, demo responses, tasks, reminders, memories, preferences, and voice transcripts—works locally without paid APIs, cloud subscriptions, or an internet connection.
2. **Provider-Agnostic AI Core:** UI and ViewModels never reference Groq or any specific vendor. All inference flows through the `AiProvider` interface emitting `Flow<AiStreamEvent>`.
3. **Voice Decoupled from AI:** Speech-to-text, text-to-speech, and call lifecycle state live in an independent `VoiceSessionManager` that feeds text turns to whatever `AiProvider` is active.
4. **Honesty Over Illusion:** Local placeholder/demo behavior is explicitly tagged (`DEMO` badge in UI, transparent copy). No fake loading stats, fake tool completions, or claimed local LLM capabilities.
5. **Unidirectional Data Flow (UDF):** Screens render immutable `StateFlow<UiState>`, emit user intents/actions to ViewModels, and react to one-shot effects (`SharedFlow<UiEffect>`) via Compose.
6. **Least Privilege & Keystore Security:** Minimal runtime permissions, user-controlled memory, and zero hardcoded or logged API credentials.

---

## 2. Layer Architecture

```mermaid
flowchart TB
    subgraph UI["UI Layer (Jetpack Compose + Material 3)"]
        Screens["Screens: Splash, Onboarding, Dashboard, Chat, Voice Call, Tasks, Memory, Settings, Profile"]
        DS["Design System (Theme, Typography, Motion, Reusable Components)"]
        Nav["Navigation Compose (Type-Safe / Route Graph)"]
    end

    subgraph VM["Presentation Layer (MVVM ViewModels)"]
        VMs["StateFlow<UiState> + User Actions + Coroutine Scopes"]
    end

    subgraph Domain["Domain Layer (Pure Kotlin Contracts & Use Cases)"]
        Models["Domain Models (Conversation, Message, Memory, Task, Reminder, VoiceSession, Settings)"]
        Repos["Repository Interfaces"]
        AiCore["AI Engine: AiProvider, SystemPromptLoader, ContextBuilder, ToolRegistry"]
        VoiceCore["Voice Engine: VoiceSessionManager, SttClient, TtsClient"]
        TaskCore["Task & Automation Interfaces: TaskScheduler, AutomationConnector (n8n stub)"]
    end

    subgraph Data["Data & Platform Layer"]
        Room["Room Database (SQLite, Versioned Schemas)"]
        DataStore["DataStore Preferences (Lightweight UI/App Flags)"]
        Keystore["SecretStorage (Android Keystore AES-256-GCM, Phase 5+)"]
        LocalDemo["LocalDemoProvider (Offline Transparent Demo)"]
        FutureGroq["GroqAiProvider (Planned, Post-v1 / Key-Gated)"]
        AndroidVoice["Android SpeechRecognizer + TextToSpeech"]
        Alarms["AlarmManager + WorkManager + NotificationCompat"]
    end

    Screens --> VMs
    DS --> Screens
    Nav --> Screens
    VMs --> Repos
    VMs --> AiCore
    VMs --> VoiceCore
    VMs --> TaskCore
    Repos --> Room
    Repos --> DataStore
    AiCore --> LocalDemo
    AiCore -.-> FutureGroq
    AiCore -.-> Keystore
    VoiceCore --> AndroidVoice
    TaskCore --> Alarms
```

---

## 3. Module Strategy & Package Structure

For maintainability and clean build times without premature Gradle multi-module overhead, Phase 1 starts with a single `:app` module organized with strict package boundaries:

```text
app/src/main/
├── assets/
│   └── addyassist_system_prompt.txt          # Modular runtime AI brain prompt
└── java/com/addyassist/app/
    ├── AddyAssistApp.kt                      # @HiltAndroidApp + Notification channels init
    ├── MainActivity.kt                       # Edge-to-edge host, splash API, Compose root
    ├── core/
    │   ├── common/                           # Result wrappers, Dispatchers, TimeProvider
    │   ├── designsystem/                     # Theme, Color, Type, Shapes, Motion, Components
    │   ├── navigation/                       # Routes, NavHost, BottomBar / Modal sheets
    │   └── security/                         # SecretStorage interface & Keystore impl (Phase 5)
    ├── data/
    │   ├── local/
    │   │   ├── db/                           # AddyDatabase, DAOs, Entities, Converters, Migrations
    │   │   └── prefs/                        # UserPreferencesDataStore
    │   ├── repository/                       # Room/DataStore repository implementations
    │   ├── ai/                               # LocalDemoProvider, (future GroqAiProvider, SSE parser)
    │   ├── voice/                            # AndroidSpeechToTextClient, AndroidTextToSpeechClient
    │   └── notification/                     # ReminderScheduler, ReminderReceiver, RescheduleWorker
    ├── domain/
    │   ├── model/                            # Pure domain data classes & enums
    │   ├── repository/                       # Repository contracts
    │   ├── ai/                               # AiProvider, AiStreamEvent, SystemPromptLoader, ContextBuilder, ToolRegistry
    │   ├── voice/                            # VoiceSessionManager, VoiceCallState, Stt/Tts contracts
    │   ├── task/                             # TaskParser (local heuristic), AutomationConnector (n8n interface)
    │   └── usecase/                          # Focused reusable business use cases
    ├── di/                                   # Hilt modules (Database, Repository, Ai, Voice, Dispatchers)
    └── feature/
        ├── splash/                           # Branded entry + first-run check
        ├── onboarding/                       # Honest intro, permissions primer, name/language setup
        ├── dashboard/                        # Calm daily hub: quick chat, voice call CTA, today's tasks, status
        ├── chat/                             # Thread list, message timeline, Markdown/code renderer, composer
        ├── voice/                            # In-app voice call UI, incoming-style sheet, live transcript
        ├── tasks/                            # Task list, filters, create/edit sheet, reminder scheduling
        ├── memory/                           # Categorized memories, search, add/edit/delete
        ├── profile/                          # Assistant identity, personality preset, language
        └── settings/                         # Theme, voice, notifications, privacy, AI provider & API placeholder, about
```

> **Future Scaling Note:** Because `domain/` and `core/designsystem/` are cleanly isolated, extracting `:core:database`, `:core:ai`, or `:core:voice` later requires minimal refactoring.

---

## 4. Technology Stack & Compatibility Baseline

| Concern | Choice | Rationale |
| :--- | :--- | :--- |
| Language | Kotlin `2.0.21` | Modern coroutines, type safety, Compose Compiler plugin |
| UI Toolkit | Jetpack Compose (BOM `2024.12.01`) + Material 3 | Declarative, smooth animations, edge-to-edge, dark/light themes |
| Navigation | Navigation Compose `2.8.x` | Standard Compose navigation with backstack preservation |
| DI | Hilt `2.52` + KSP | Compile-time safe dependency injection across ViewModels, Workers, Services |
| Async | Kotlin Coroutines & `Flow` | First-class streaming support for AI tokens, DB observation, voice state |
| Local DB | Room `2.6.x` (`exportSchema = true`) | Structured relational queries, compile-time SQL verification, testable migrations |
| Lightweight Prefs | Jetpack DataStore (Preferences) | Async, type-safe flags (onboarding, theme, UI state) |
| Scheduling | `AlarmManager` + `WorkManager` | Local reminders surviving app kill & device reboot |
| Voice STT / TTS | Android `SpeechRecognizer` + `TextToSpeech` | Zero-cost native Android voice APIs; graceful availability fallbacks |
| Build | Gradle Kotlin DSL + Version Catalog (`libs.versions.toml`) | Reproducible, maintainable dependency management |
| JDK | OpenJDK 21 | Matches VM environment and GitHub Actions `temurin` 21 |
| SDK Levels | `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` | Broad compatibility (Android 8.0–15) and modern APIs |

---

## 5. Design System Direction

AddyAssist aims for a **calm, refined personal-instrument aesthetic**—distinctive, minimal, and trustworthy, avoiding cliché neon/glassmorphism AI dashboards.

### Color Palette Tokens (Initial Direction)
- **Light Theme (Warm Alabaster + Ink + Mineral Teal)**
  - Background: `#F7F7F5`
  - Surface / Cards: `#FFFFFF`
  - Surface Variant / Subtle Fill: `#EFEFED`
  - Primary Accent (Mineral Teal): `#1B5E63`
  - On-Primary: `#FFFFFF`
  - Primary Text (Deep Ink): `#141619`
  - Secondary Text (Slate): `#5A616A`
  - Divider / Outline: `#DFE2E5`
  - Status Colors: Success `#1F6E4A`, Warning `#9A6300`, Error `#B3261E`, Demo Badge `#4A5568`
- **Dark Theme (Obsidian Slate + Soft Mineral Teal)**
  - Background: `#0F1114`
  - Surface / Cards: `#181B20`
  - Surface Variant: `#22262D`
  - Primary Accent: `#5CB3B8`
  - On-Primary: `#062426`
  - Primary Text: `#E9ECEF`
  - Secondary Text: `#9AA2AC`
  - Divider / Outline: `#2C323B`
  - Status Colors: Success `#57C492`, Warning `#E0A84B`, Error `#F28B82`, Demo Badge `#94A3B8`

### Visual Principles
- Crisp 1dp hairline borders and gentle tonal shifts instead of heavy shadows or nested cards.
- Generous whitespace, comfortable touch targets (min 48dp), consistent 4dp/8dp spacing grid.
- Tabular numeric typography (`tnum`) for voice call timers and timestamps.
- Clear status chip indicating active AI engine (e.g., `Offline · Demo Mode`) so users always know what is running.
- Smooth, purposeful animations (state transitions, subtle listening pulse ring on voice call, message appearance) respecting system reduce-motion settings.
- Brand Identity: Custom adaptive vector launcher icon (refined geometric monogram/beacon mark in Mineral Teal & Ivory) + Android 12+ SplashScreen API integration.

---

## 6. Navigation Structure

- **Entry Gate:** `Splash` → `Onboarding` (first launch only) → `Main Graph`
- **Top-Level Destinations (Clean 4-item Bottom Navigation Bar):**
  1. `Home` (Dashboard — greeting, active provider pill, Start Chat / Start Voice Call actions, due tasks snapshot, recent threads)
  2. `Chat` (Conversation list & active thread workspace)
  3. `Tasks` (Tasks & scheduled reminders)
  4. `Memory` (Curated long-term memories)
- **Secondary / Full-Screen Destinations:**
  - `VoiceCall` (dedicated full-screen in-app voice session; reachable from Dashboard, Chat top bar, or simulated incoming-call prompt)
  - `IncomingVoiceSession` (incoming-call-style overlay when assistant initiates a local check-in session)
  - `AssistantProfile` (assistant name, personality preset, language, AI brain spec summary)
  - `Settings` (theme, voice, notifications, privacy, AI provider/API placeholder, legal/about)

---

## 7. Future Extensibility Points

| Integration | Architecture Hook Ready By | External Account Required? |
| :--- | :--- | :--- |
| **Groq API (LLM)** | `AiProvider` interface + `GroqAiProvider` spec (Phase 5) | Yes (user's own key, stored in Keystore) |
| **Other LLM Providers** | `AiProvider` + `AiProviderRegistry` | Yes (provider-dependent) |
| **Cloud STT / TTS / Realtime Voice** | `SttClient` & `TtsClient` interfaces (Phase 3) | Optional |
| **n8n Automation** | `AutomationConnector` interface (Phase 4–5) | Yes (user's n8n instance) |
| **Supabase / Cloud Memory Sync** | `MemorySyncAdapter` interface (future) | Yes (user's Supabase project) |
| **External Tools / APIs** | `ToolRegistry` + risk-gated confirmation policy (Phase 5) | Tool-dependent |
