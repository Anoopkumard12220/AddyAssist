interface SpeechRecognitionLike {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  onresult: ((ev: { results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }> }) => void) | null;
  onerror: ((ev: { error: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
  abort: () => void;
}

type SpeechCtor = new () => SpeechRecognitionLike;

export function getSpeechRecognitionConstructor(): SpeechCtor | null {
  const w = window as unknown as {
    SpeechRecognition?: SpeechCtor;
    webkitSpeechRecognition?: SpeechCtor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

export function isSpeechRecognitionSupported(): boolean {
  return getSpeechRecognitionConstructor() !== null;
}

export function isSpeechSynthesisSupported(): boolean {
  return typeof window !== "undefined" && "speechSynthesis" in window;
}

function pickBoldMaleVoice(lang: string): SpeechSynthesisVoice | null {
  if (!isSpeechSynthesisSupported()) return null;
  const voices = window.speechSynthesis.getVoices();
  if (!voices.length) return null;
  const hints = ["male", "rishi", "daniel", "arthur", "oliver", "ryan", "guy", "matthew", "andrew", "david", "mark", "google uk english male"];
  const targetPrefix = lang.slice(0, 2).toLowerCase();

  let best: SpeechSynthesisVoice | null = null;
  let bestScore = -999;
  for (const v of voices) {
    const name = v.name.toLowerCase();
    let score = 0;
    if (v.lang.toLowerCase() === lang.toLowerCase()) score += 30;
    else if (v.lang.toLowerCase().startsWith(targetPrefix)) score += 18;
    else if (v.lang.toLowerCase().startsWith("en")) score += 8;
    if (hints.some((h) => name.includes(h))) score += 60;
    if (/female|samantha|zira|victoria|karen|moira|tessa|aria/i.test(name)) score -= 70;
    if (score > bestScore) {
      bestScore = score;
      best = v;
    }
  }
  return best;
}

export function speakText(
  text: string,
  lang: string,
  onEnd?: () => void
): void {
  if (!isSpeechSynthesisSupported()) {
    onEnd?.();
    return;
  }
  window.speechSynthesis.cancel();
  const utter = new SpeechSynthesisUtterance(text);
  const voice = pickBoldMaleVoice(lang);
  if (voice) utter.voice = voice;
  utter.lang = lang;
  // Studio bold deep male baritone tuning
  utter.pitch = 0.78;
  utter.rate = 0.94;
  utter.onend = () => onEnd?.();
  utter.onerror = () => onEnd?.();
  window.speechSynthesis.speak(utter);
}

export function stopSpeaking(): void {
  if (isSpeechSynthesisSupported()) {
    window.speechSynthesis.cancel();
  }
}
