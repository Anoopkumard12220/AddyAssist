# AddyAssist — Voice Session Architecture

**Status:** Phase 0 Baseline Specification (Implementation in Phase 3)  
**Scope:** In-app voice conversation session (NOT cellular/SIM telephony)  

> **Honesty & Capability Notice**  
> AddyAssist voice mode is an **in-app speech interaction loop** built on Android's native `SpeechRecognizer` and `TextToSpeech` APIs. It does **not** use a phone number, VoIP carrier, or paid realtime voice API. When connected to `LocalDemoProvider`, spoken replies are explicitly labeled as **demo responses** and are **not** real-time AI voice intelligence.

---

## 1. Design Goals

1. **Decoupled from AI Provider:** `VoiceSessionManager` handles audio turn-taking, permissions, muting, duration, and errors; it simply sends recognized text to `AiProvider.sendMessage(...)` and speaks completed sentences via `TtsClient`.
2. **Explicit User Consent:** Never activates the microphone in the background or silently transmits audio. Recording starts only after explicit user action (`Start Call`, `Unmute`, or tapping `Accept` on an incoming session prompt).
3. **Graceful Degradation:** Works cleanly across devices with or without Google Speech Services, offline language packs, or TTS voices. Surface actionable status messages instead of crashing.
4. **Lifecycle Safety:** Properly pauses/cancels recognition and TTS on `onStop` / call end / audio focus loss / incoming cellular call.
5. **Future Streaming Voice Ready:** Interfaces allow plugging in Whisper/Deepgram STT, ElevenLabs/Kokoro TTS, or realtime WebRTC/WebSocket engines later without touching the UI.

---

## 2. State Machine

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> IncomingPrompt : Assistant local check-in
    IncomingPrompt --> RequestingPermission : User taps Accept
    IncomingPrompt --> Ended : User taps Decline
    Idle --> RequestingPermission : User taps Start Voice Call
    RequestingPermission --> Listening : RECORD_AUDIO granted & STT available
    RequestingPermission --> Error : Permission denied / STT unavailable
    Listening --> Muted : User taps Mute
    Muted --> Listening : User taps Unmute
    Listening --> Processing : Final transcript received
    Processing --> Speaking : Assistant reply ready (auto-speak on)
    Processing --> Listening : Assistant reply ready (auto-speak off)
    Speaking --> Listening : TTS finished (hands-free turn-taking)
    Speaking --> Muted : User taps Mute while speaking
    Speaking --> Listening : User taps Interrupt / Barge-in
    Listening --> Error : STT error (non-silence)
    Processing --> Error : AI provider error
    Speaking --> Error : TTS error
    Error --> Listening : User taps Retry
    Listening --> Ended : User taps End Call
    Muted --> Ended : User taps End Call
    Processing --> Ended : User taps End Call
    Speaking --> Ended : User taps End Call
    Error --> Ended : User taps End Call
    Ended --> [*]
```

---

## 3. Core Interfaces (Phase 3)

- **`VoiceSessionManager`**
  - Exposes `val sessionState: StateFlow<VoiceSessionUiState>` (call phase, muted flag, elapsed seconds, partial transcript, live messages, connection/provider status, active error, `isDemoMode`).
  - Actions: `startSession(conversationId?)`, `presentIncomingSession(reason)`, `acceptIncoming()`, `declineIncoming()`, `toggleMute()`, `interruptSpeaking()`, `submitTypedFallback(text)`, `endSession()`.
- **`SpeechToTextClient`**
  - `isAvailable(): Boolean`
  - `startListening(localeTag: String): Flow<SttEvent>` (`Ready`, `PartialResult(text)`, `FinalResult(text)`, `RmsChanged(level)`, `Error(type, message)`)
  - `stopListening()` / `cancel()`
  - Default implementation: `AndroidSpeechToTextClient` wrapping `android.speech.SpeechRecognizer` on the Main thread (strict Android API requirement).
- **`TextToSpeechClient`**
  - `initialize(preferredLocaleTag: String): TtsInitResult` (checks installed Hindi/English/India locales with fallback)
  - `speak(text: String, rate: Float, pitch: Float, utteranceId: String): Flow<TtsEvent>` (`Started`, `Completed`, `Error`)
  - `stop()` / `shutdown()`
  - Note: Strips raw markdown formatting before speaking so TTS reads cleanly.

---

## 4. Permission & Edge-Case Handling

| Scenario | Required Handling |
| :--- | :--- |
| `RECORD_AUDIO` not granted | Show calm rationale sheet before system prompt; offer typed-fallback input if denied |
| `RECORD_AUDIO` permanently denied | Display clear message + deep link to Android App Settings |
| `SpeechRecognizer.isRecognitionAvailable(context) == false` | Transition to clear non-fatal notice; allow reading replies and using text input during the session |
| `ERROR_NO_MATCH` / `ERROR_SPEECH_TIMEOUT` | Normal silence during turn—show gentle `"Didn't catch that"` status and offer clean retry or controlled re-listen (bounded retry count to avoid battery drain / infinite loops) |
| Audio focus lost / real phone call arrives | Immediately pause STT, stop TTS, mute session, inform user |
| App backgrounded / destroyed | Cancel active `SpeechRecognizer` and release TTS cleanly; persist session summary row in `voice_sessions` |
| Offline with cloud-only STT engine | Catch `ERROR_NETWORK` / `ERROR_SERVER`, explain device STT requires internet or offline language pack |
| Bluetooth / earpiece / speaker routing | Support system audio routing cleanly via `AudioManager` focus request |

---

## 5. UI Experience Specification

- **Active Voice Call Screen:**
  - Minimal calm surface (dark-friendly obsidian or theme-adaptive background).
  - Top status line: `AddyAssist · In-App Voice` + transparent provider pill (`Offline Demo` or active provider) + tabular call timer (`00:42`).
  - Central restrained reactive halo/ring reflecting actual state (`Idle`, `Listening` RMS pulse, `Thinking`, `Speaking`, `Muted`).
  - Live partial transcript caption area (expandable drawer to view full conversation transcript and seamlessly switch to Chat).
  - Bottom controls (accessible, large touch targets): `Mute / Unmute`, `Chat` (switch view), `End Call` (clear crimson button).
- **Incoming-Call-Style Screen:**
  - Triggered locally (e.g., user tests incoming experience from Dashboard/Settings or taps a scheduled local voice check-in notification).
  - Shows assistant avatar/mark, reason label (e.g., `"Scheduled reminder check-in"`), `Decline`, and `Accept`.
  - Never uses fake SIM/caller-ID spoofing or intrusive full-screen lockscreen takeover without explicit permission.

---

## 6. Transcript Persistence

Every voice session creates:
1. A row in `voice_sessions` recording start/end timestamps, duration, direction, provider ID, demo flag, and terminal state.
2. User/assistant turns appended to the linked `messages` table with `source_channel = "VOICE"`, so users can seamlessly open the same conversation in Chat right after ending the call.

---

## 7. Future Realtime Voice Migration Path

When migrating beyond native Android STT/TTS:
1. Implement `CloudSttClient` / `RealtimeVoiceTransport` behind existing interfaces.
2. Add user-configurable voice engine setting (`Android Native` vs future cloud engine).
3. Keep explicit microphone consent indicator and one-tap mute/end always visible.
