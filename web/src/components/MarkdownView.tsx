import { useState, type ReactNode } from "react";
import { Check, Copy } from "lucide-react";

function renderInline(text: string): ReactNode[] {
  const tokens: ReactNode[] = [];
  const regex = /(`[^`]+`|\*\*[^*]+\*\*|\[[^\]]+\]\(https?:\/\/[^)]+\))/g;
  let lastIndex = 0;
  let match: RegExpExecArray | null;
  let key = 0;

  while ((match = regex.exec(text)) !== null) {
    if (match.index > lastIndex) {
      tokens.push(text.slice(lastIndex, match.index));
    }
    const token = match[0];
    if (token.startsWith("`")) {
      tokens.push(
        <code
          key={key++}
          className="rounded bg-[var(--surface-variant)] px-1.5 py-0.5 font-mono text-[0.86em] text-[var(--primary)]"
        >
          {token.slice(1, -1)}
        </code>
      );
    } else if (token.startsWith("**")) {
      tokens.push(
        <strong key={key++} className="font-semibold">
          {token.slice(2, -2)}
        </strong>
      );
    } else {
      const linkMatch = token.match(/^\[([^\]]+)\]\((https?:\/\/[^)]+)\)$/);
      if (linkMatch) {
        tokens.push(
          <a
            key={key++}
            href={linkMatch[2]}
            target="_blank"
            rel="noopener noreferrer"
            className="text-[var(--primary)] underline decoration-[var(--primary)]/40 hover:decoration-[var(--primary)]"
          >
            {linkMatch[1]}
          </a>
        );
      } else {
        tokens.push(token);
      }
    }
    lastIndex = match.index + token.length;
  }

  if (lastIndex < text.length) tokens.push(text.slice(lastIndex));
  return tokens;
}

function CodeBlock({ lang, code }: { lang: string; code: string }) {
  const [copied, setCopied] = useState(false);

  const onCopy = () => {
    navigator.clipboard?.writeText(code).catch(() => {});
    setCopied(true);
    setTimeout(() => setCopied(false), 1600);
  };

  return (
    <div className="my-2.5 overflow-hidden rounded-xl border border-[var(--border)] bg-[#14171c] text-[#e9ecef]">
      <div className="flex items-center justify-between border-b border-white/10 px-3 py-1.5 text-[11px] font-mono text-[#9aa2ac]">
        <span>{lang || "code"}</span>
        <button
          onClick={onCopy}
          className="flex items-center gap-1 rounded px-2 py-0.5 hover:bg-white/10 hover:text-white transition"
        >
          {copied ? <Check className="h-3 w-3" /> : <Copy className="h-3 w-3" />}
          {copied ? "Copied" : "Copy"}
        </button>
      </div>
      <pre className="overflow-x-auto p-3 text-[13px] leading-relaxed font-mono">
        <code>{code}</code>
      </pre>
    </div>
  );
}

export function MarkdownView({ content }: { content: string }) {
  const parts = content.split(/(```[\s\S]*?```)/g);

  return (
    <div className="space-y-2 text-[14.5px] leading-relaxed break-words">
      {parts.map((part, idx) => {
        if (part.startsWith("```") && part.endsWith("```")) {
          const inner = part.slice(3, -3);
          const firstNewline = inner.indexOf("\n");
          const lang = firstNewline >= 0 ? inner.slice(0, firstNewline).trim() : "";
          const code = firstNewline >= 0 ? inner.slice(firstNewline + 1).replace(/\n$/, "") : inner;
          return <CodeBlock key={idx} lang={lang} code={code} />;
        }

        const lines = part.split("\n");
        const nodes: ReactNode[] = [];
        lines.forEach((rawLine, lineIdx) => {
          const line = rawLine.trimEnd();
          if (!line.trim()) {
            return;
          }
          if (/^###\s+/.test(line)) {
            nodes.push(
              <h4 key={lineIdx} className="pt-1 font-semibold text-[15px]">
                {renderInline(line.replace(/^###\s+/, ""))}
              </h4>
            );
          } else if (/^##\s+/.test(line)) {
            nodes.push(
              <h3 key={lineIdx} className="pt-1.5 font-semibold text-[16px]">
                {renderInline(line.replace(/^##\s+/, ""))}
              </h3>
            );
          } else if (/^#\s+/.test(line)) {
            nodes.push(
              <h2 key={lineIdx} className="pt-1.5 font-semibold text-[17px]">
                {renderInline(line.replace(/^#\s+/, ""))}
              </h2>
            );
          } else if (/^[-*]\s+/.test(line.trim())) {
            nodes.push(
              <div key={lineIdx} className="flex gap-2 pl-1">
                <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-[var(--primary)]" />
                <span>{renderInline(line.trim().replace(/^[-*]\s+/, ""))}</span>
              </div>
            );
          } else if (/^\d+\.\s+/.test(line.trim())) {
            const m = line.trim().match(/^(\d+\.)\s+(.*)$/);
            nodes.push(
              <div key={lineIdx} className="flex gap-2 pl-1">
                <span className="shrink-0 font-mono text-xs text-[var(--ink-muted)] pt-0.5">
                  {m?.[1]}
                </span>
                <span>{renderInline(m?.[2] ?? "")}</span>
              </div>
            );
          } else {
            nodes.push(<p key={lineIdx}>{renderInline(line)}</p>);
          }
        });
        return <div key={idx} className="space-y-1.5">{nodes}</div>;
      })}
    </div>
  );
}
