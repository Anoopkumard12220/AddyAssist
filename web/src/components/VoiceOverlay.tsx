import { useEffect, useRef, useState } from "react";
import { Mic, MicOff, PhoneOff, Send, Volume2, VolumeX, AlertCircle } from "lucide-react";
import { apiClient } from "../lib/apiClient";
import {
  getSpeechRecognitionConstructor,
  isSpeechRecognitionSupported,
  isSpeechSynthesisSupported,
  speakText,
  stopSpeaking,
} from "../lib/speech";
import type { AppSettings, ChatMessage, MemoryItem, ProviderId, TaskItem } from "../types";

interface Props {
  open: boolean;
  onClose: () => void;
  provider: ProviderId;
  settings: AppSettings;
  memories: MemoryItem[];
  tasks: TaskItem[];
  history: ChatMessage[];
  onAppendTurn: (userText: string, assistantText: string, provider: ProviderId, model: string) => void;
}

type VoicePhase = "idle" | "listening" | "thinking" | "speaking" | "error";

export function VoiceOverlay({
  open,
  onClose,
  provider,
  settings,
  memories,
  tasks,
  history,
  onAppendTurn,
}: Props) {
  const [phase, setPhase] = useState<VoicePhase>("idle");
  const [muted, setMuted] = useState(false);
  const [autoSpeak, setAutoSpeak] = useState(settings.voiceAutoSpeak);
  const [elapsed, setElapsed] = useState(0);
  const [transcript, setTranscript] = useState("");
  const [replyText, setReplyText] = useState("");
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [typedInput, setTypedInput] = useState("");

  const recRef = useRef<{ stop: () => void; abort: () => void } | null>(null);
  const sttSupported = isSpeechRecognitionSupported();
  const ttsSupported = isSpeechSynthesisSupported();

  useEffect(() => {
    if (!open) {
      recRef.current?.abort();
      stopSpeaking();
      setPhase("idle");
      setElapsed(0);
      setTranscript("");
      setReplyText("");
      setErrorMsg(null);
      return;
    }
    const id = setInterval(() => setElapsed((s) => s + 1), 1000);
    return () => {
      clearInterval(id);
      recRef.current?.abort();
      stopSpeaking();
    };
  }, [open]);

  if (!open) return null;

  const formatTimer = (sec: number) => {
    const m = Math.floor(sec / 60).toString().padStart(2, "0");
    const s = (sec % 60).toString().padStart(2, "0");
    return `${m}:${s}`;
  };

  const langTag =
    settings.language === "HINDI" ? "hi-IN" : settings.language === "ENGLISH" ? "en-US" : "en-IN";

  const sendTurn = async (userText: string) => {
    const clean = userText.trim();
    if (!clean) return;
    setPhase("thinking");
    setErrorMsg(null);
    setTranscript(clean);
    try {
      const msgs = [
        ...history
          .filter((m) => !m.isError)
          .slice(-8)
          .map((m) => ({ role: m.role, content: m.content })),
        { role: "user" as const, content: clean },
      ];
      const res = await apiClient.voiceTurn({
        provider,
        messages: msgs,
        settings,
        memories,
        tasks,
      });
      setReplyText(res.spokenText || res.reply);
      onAppendTurn(clean, res.reply, res.provider, res.model);

      if (autoSpeak && ttsSupported) {
        setPhase("speaking");
        speakText(res.spokenText || res.reply, langTag, () => setPhase("idle"));
      } else {
        setPhase("idle");
      }
    } catch (err) {
      setPhase("error");
      setErrorMsg(err instanceof Error ? err.message : "Voice turn failed.");
    }
  };

  const startListening = () => {
    setErrorMsg(null);
    if (!sttSupported) {
      setErrorMsg("Your browser does not support Web Speech Recognition. Use Chrome/Edge or type below.");
      return;
    }
    const Ctor = getSpeechRecognitionConstructor();
    if (!Ctor) return;
    stopSpeaking();

    const rec = new Ctor();
    rec.lang = langTag;
    rec.continuous = false;
    rec.interimResults = true;
    let finalText = "";

    rec.onresult = (event) => {
      let interim = "";
      for (let i = 0; i < event.results.length; i++) {
        const res = event.results[i];
        if (res.isFinal) finalText += res[0].transcript + " ";
        else interim += res[0].transcript;
      }
      setTranscript((finalText + interim).trim());
    };

    rec.onerror = (ev) => {
      if (ev.error === "no-speech" || ev.error === "aborted") {
        setPhase("idle");
        return;
      }
      setPhase("error");
      setErrorMsg(`Microphone / Speech error: ${ev.error}`);
    };

    rec.onend = () => {
      recRef.current = null;
      if (finalText.trim()) {
        void sendTurn(finalText.trim());
      } else if (phase === "listening") {
        setPhase("idle");
      }
    };

    recRef.current = rec;
    setMuted(false);
    setPhase("listening");
    setTranscript("");
    rec.start();
  };

  const toggleMute = () => {
    if (phase === "listening") {
      recRef.current?.abort();
      setPhase("idle");
      setMuted(true);
    } else if (phase === "speaking") {
      stopSpeaking();
      setPhase("idle");
    } else {
      setMuted((m) => !m);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-[#050811] bg-cover bg-center text-[#F1F5F9] p-6"
      style={{ backgroundImage: 'linear-gradient(rgba(5,8,17,0.55), rgba(5,8,17,0.85)), url("/images/bg_voice_call.jpg")' }}
    >
      <div className="flex items-center justify-between">
        <div>
          <p className="text-sm font-bold text-white">{settings.assistantName} · Voice</p>
          <p className="text-xs text-sky-300">
            {provider === "gemini" ? "Pro" : "Normal"} · Bold Male Voice
          </p>
        </div>
        <span className="rounded-full border border-[#2C323B] bg-[#181B20] px-3 py-1 font-mono text-xs tabular-nums text-[#9AA2AC]">
          {formatTimer(elapsed)}
        </span>
      </div>

      {!sttSupported && (
        <div className="mt-4 flex items-center gap-2 rounded-xl border border-amber-500/30 bg-amber-500/10 px-3.5 py-2.5 text-xs text-amber-200">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>
            Browser speech recognition is unavailable here. Chrome & Edge on desktop/Android support voice input. You can type below anytime.
          </span>
        </div>
      )}

      <div className="flex flex-1 flex-col items-center justify-center text-center">
        <div className="relative flex h-36 w-36 items-center justify-center">
          {(phase === "listening" || phase === "speaking") && (
            <span className="animate-pulse-ring absolute inset-0 rounded-full border-2 border-[#5CB3B8]/70" />
          )}
          <button
            onClick={() => (phase === "listening" ? recRef.current?.stop() : startListening())}
            className={`relative flex h-28 w-28 items-center justify-center rounded-full border transition ${
              phase === "listening"
                ? "border-[#5CB3B8] bg-[#183A3D] text-[#BCE9EC]"
                : phase === "speaking"
                  ? "border-[#57C492] bg-[#163326] text-[#8CE2B7]"
                  : "border-[#2C323B] bg-[#181B20] text-[#E9ECEF] hover:border-[#5CB3B8]"
            }`}
            aria-label={phase === "listening" ? "Stop listening" : "Tap to speak"}
          >
            {phase === "speaking" ? <Volume2 className="h-10 w-10" /> : <Mic className="h-10 w-10" />}
          </button>
        </div>

        <p className="mt-5 text-sm font-medium capitalize text-[#5CB3B8]">
          {phase === "idle"
            ? "Tap microphone to speak"
            : phase === "listening"
              ? "Listening..."
              : phase === "thinking"
                ? "Thinking..."
                : phase === "speaking"
                  ? "Speaking..."
                  : "Needs attention"}
        </p>

        {transcript && (
          <p className="mt-4 max-w-md text-sm text-[#9AA2AC]">You: “{transcript}”</p>
        )}
        {replyText && (
          <p className="mt-3 max-w-lg text-base leading-relaxed text-[#E9ECEF]">{replyText}</p>
        )}
        {errorMsg && (
          <p className="mt-3 max-w-md rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-2 text-xs text-red-200">
            {errorMsg}
          </p>
        )}
      </div>

      {/* Typed fallback */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (typedInput.trim()) {
            const val = typedInput;
            setTypedInput("");
            void sendTurn(val);
          }
        }}
        className="mx-auto mb-5 flex w-full max-w-md items-center gap-2 rounded-2xl border border-[#2C323B] bg-[#181B20] p-1.5 pl-3.5"
      >
        <input
          value={typedInput}
          onChange={(e) => setTypedInput(e.target.value)}
          placeholder="Or type a voice turn..."
          className="flex-1 bg-transparent text-sm text-[#E9ECEF] placeholder-[#9AA2AC] outline-none"
        />
        <button
          type="submit"
          className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#5CB3B8] text-[#062426]"
          aria-label="Send"
        >
          <Send className="h-4 w-4" />
        </button>
      </form>

      {/* Bottom controls */}
      <div className="flex items-center justify-center gap-4">
        <button
          onClick={toggleMute}
          className="flex h-12 w-12 items-center justify-center rounded-full border border-[#2C323B] bg-[#181B20] hover:bg-[#22262D]"
          title={muted ? "Unmute" : "Mute / Stop"}
        >
          {muted ? <MicOff className="h-5 w-5 text-amber-300" /> : <Mic className="h-5 w-5" />}
        </button>

        <button
          onClick={() => {
            stopSpeaking();
            setAutoSpeak((v) => !v);
          }}
          className="flex h-12 w-12 items-center justify-center rounded-full border border-[#2C323B] bg-[#181B20] hover:bg-[#22262D]"
          title={autoSpeak ? "Disable auto-speak" : "Enable auto-speak"}
        >
          {autoSpeak ? <Volume2 className="h-5 w-5" /> : <VolumeX className="h-5 w-5 text-[#9AA2AC]" />}
        </button>

        <button
          onClick={() => {
            recRef.current?.abort();
            stopSpeaking();
            onClose();
          }}
          className="flex h-12 items-center gap-2 rounded-full bg-[#B3261E] px-6 text-sm font-medium text-white hover:opacity-90"
        >
          <PhoneOff className="h-4 w-4" />
          End
        </button>
      </div>
    </div>
  );
}
