# AddyAssist — Known Limitations & Honest Status

**Version:** 1.0.0

## 1. Live AI Provider Testing Status
- **Groq (`openai/gpt-oss-120b`)** and **Google Gemini (`gemini-3.5-flash-lite`)** integrations are **implemented against official REST/SSE APIs** and verified via TypeScript compilation and missing-key/validation/auth HTTP tests.
- **Not live-tested in this environment** because no real `GROQ_API_KEY` or `GEMINI_API_KEY` credentials are present in the build VM. Test them immediately after deploying to Vercel via **Settings → Test Connection** (or `POST /api/providers/test`).

## 2. Backend & Authentication
- **Single-Owner Token Auth:** Designed for personal use (`ADDYASSIST_ACCESS_TOKEN`). Not a multi-tenant user account system.
- **Open Preview Mode:** If `ADDYASSIST_ACCESS_TOKEN` is unset on Vercel, endpoints stay open behind IP rate limiting (with visible warning).
- **Serverless Memory Rate Limiting:** In-memory sliding windows reset across Vercel cold starts and instances. Add Redis/Upstash if deploying for heavy public traffic.
- **No Cloud Database Sync Yet:** Conversations, tasks, and approved memories persist locally (Room SQLite on Android, browser `localStorage` on Web). Cross-device cloud sync (Supabase) is planned for a future release.

## 3. Public APIs
- All 10 public APIs (`Open-Meteo`, `Wikipedia`, `Free Dictionary`, `Frankfurter`, `Hacker News`, `CoinGecko`, `REST Countries`, `Nager.Date`, `Open Library`, `Advice Slip`) are keyless and third-party operated; availability and upstream rate limits (e.g., CoinGecko free tier) are outside AddyAssist's control.
- `Frankfurter` ECB currency rates were live-verified from this VM (`USD → INR`).

## 4. Voice Limitations
- **Web:** Web Speech API (`SpeechRecognition` / `webkitSpeechRecognition`) works best in Chrome, Edge, and Android Chrome; Firefox/some Safari contexts lack full STT support. Typed fallback is always shown.
- **Android:** Native `SpeechRecognizer` & `TextToSpeech` accuracy (especially Hinglish) and offline/privacy behavior depend on installed OEM speech services. Neither platform is cellular SIM telephony.

## 5. Android Build & UI
- Unit tests and APK compilation run in CI/headless VM, without an Android emulator for automated visual screenshot verification.
- Exact alarms are avoided in favor of `AlarmManager.set(...)` inexact scheduling for reliable compatibility across Android 12–15 without special-permission friction.
