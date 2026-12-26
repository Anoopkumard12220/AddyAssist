# AddyAssist — Privacy Policy

**Version:** 1.0.0

1. **Local Storage First:**
   - **Android:** Conversations, tasks, reminders, approved memories, and voice session metadata live locally in Room SQLite (`MODE_PRIVATE`).
   - **Web:** Conversations, tasks, approved memories, and non-secret UI preferences live locally in browser `localStorage`.
2. **No Provider Keys on Clients:** `GROQ_API_KEY` and `GEMINI_API_KEY` exist only on your Vercel serverless deployment. Optional backend access tokens use Android Keystore AES-256-GCM (Android) or `HttpOnly` session cookies (Web)—never `localStorage`.
3. **What Leaves Your Device:**
   - When using **Local Demo Mode** (Android), zero prompts leave your device.
   - When using **Groq** or **Google Gemini**, your chat turn, selected recent history, and approved memories/open tasks are sent over HTTPS through your Vercel backend to the provider you chose.
   - When using the **10 Public APIs** (either via Live Hub or automatic chat grounding), only the relevant query parameter (e.g., city name, currency pair, dictionary word) is sent to that public API (Open-Meteo, Wikipedia, Free Dictionary, Frankfurter, Hacker News, CoinGecko, REST Countries, Nager.Date, Open Library, Advice Slip).
4. **Voice & Permissions:**
   - Microphone is never activated in the background. On Android/Web, platform speech recognition services may process audio according to the OS/browser vendor's privacy policy when offline speech packs are absent.
   - Android requests `RECORD_AUDIO` only when starting Voice, and `POST_NOTIFICATIONS` (Android 13+) only for task reminders.
5. **No Tracking or Ads:** AddyAssist includes zero ad SDKs, telemetry, or third-party analytics.
