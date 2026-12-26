# AddyAssist — Web & Unified Dual-Platform Architecture

**Version:** 1.0.0  
**Stack:** React 18 + TypeScript + Vite 6 + Tailwind CSS v4 + Safe PWA Service Worker + Vercel Serverless Functions (Node.js 22)

---

## 1. System Architecture

```mermaid
flowchart LR
    subgraph Clients["Unified Clients (Same Personality & API)"]
        Web["Web PWA (web/)\nReact + Vite + Tailwind\nWeb Speech API"]
        Android["Native Android APK (app/)\nKotlin + Compose + Room\nSpeechRecognizer + TTS + Keystore"]
    end

    subgraph Vercel["Vercel Serverless Backend (api/)"]
        Auth["auth.ts\nHttpOnly Cookie / Bearer Token"]
        RL["rateLimit.ts\nSliding Window"]
        Prompt["prompt.ts\nShared addyassist_system_prompt.txt"]
        Chat["POST /api/chat (SSE)"]
        Voice["POST /api/voice"]
        Tasks["POST /api/tasks"]
        Tools["GET/POST /api/tools"]
        Prov["GET /api/providers\nPOST /api/providers/test"]
        Health["GET /api/health"]
    end

    subgraph External["External APIs (Keys strictly server-side)"]
        Groq["Groq Cloud API\n(openai/gpt-oss-120b)"]
        Gemini["Google Gemini API\n(gemini-3.5-flash-lite)"]
        Public["10 Keyless Public APIs\nOpen-Meteo, Wikipedia, Dictionary,\nFrankfurter FX, HN, CoinGecko,\nREST Countries, Nager.Date,\nOpen Library, Advice Slip"]
    end

    Web -->|"Same-origin /api/*\nHttpOnly Cookie"| Vercel
    Android -->|"HTTPS + Bearer Token\n(Android Keystore)"| Vercel
    Chat --> Prompt
    Voice --> Prompt
    Chat --> Groq
    Chat --> Gemini
    Chat --> Public
    Voice --> Groq
    Voice --> Gemini
    Tasks --> Groq
    Tasks --> Gemini
    Tools --> Public
    Prov --> Groq
    Prov --> Gemini
```

---

## 2. Shared System Prompt (Single Source of Truth)
`vercel.json` bundles `app/src/main/assets/addyassist_system_prompt.txt` directly into Vercel functions (`includeFiles`). Both the Android app and the Web PWA share the exact same AddyAssist identity, safety rules, multilingual behavior (English/Hindi/Hinglish), and personality presets (`BALANCED`, `CONCISE`, `MENTOR`, `WARM`).

---

## 3. Web App Features (`web/`)
- **Chat (`App.tsx`):** SSE streaming, Stop (`AbortController`), Regenerate, Copy, multi-conversation sidebar (create, rename, clear, delete), starter prompts, inline Groq/Gemini selector, source citation chips.
- **Safe Markdown (`MarkdownView.tsx`):** Pure React renderer supporting headings, bold, inline code, fenced code blocks with Copy button, lists, and HTTPS links. Zero `dangerouslySetInnerHTML`.
- **Live Public API Hub (`LiveHubView.tsx`):** Interactive interface for all 10 keyless public APIs with one-click *"Ask Addy about this"*.
- **Voice Session (`VoiceOverlay.tsx`):** Browser Web Speech API (`SpeechRecognition` + `speechSynthesis`) with explicit browser support warnings and typed fallback.
- **Tasks (`TasksView.tsx`):** Natural-language English/Hinglish extraction via `POST /api/tasks` (heuristic & AI modes).
- **Memory (`MemoryView.tsx`):** User-approved categorized memories strictly separated from chat history.
- **Settings (`SettingsModal.tsx`):** Theme, assistant name, tone, language, auto public-API grounding toggle, provider selector with live Test Connection, HttpOnly cookie sign-in, and backend health summary.
- **PWA (`manifest.webmanifest`, `sw.js`):** Installable app shell. `sw.js` caches ONLY static shell files and **never** caches `/api/*` or private user data.
