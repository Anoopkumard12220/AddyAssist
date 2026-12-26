import { useState, type ReactNode } from "react";
import { BarChart3, Check, Copy } from "lucide-react";

function renderInline(text: string): ReactNode[] {
  const tokens: ReactNode[] = [];
  const regex = /(`[^`]+`|\*\*[^*]+\*\*|\[[^\]]+\]\(https?:\/\/[^)]+\))/g;
  let lastIndex = 0;
  let match: RegExpExecArray | null;
  let key = 0;

  while ((match = regex.exec(text)) !== null) {
    if (match.index > lastIndex) tokens.push(text.slice(lastIndex, match.index));
    const token = match[0];
    if (token.startsWith("`")) {
      tokens.push(
        <code
          key={key++}
          className="rounded-md bg-[var(--primary-soft)] px-1.5 py-0.5 font-mono text-[0.86em] font-medium text-[var(--primary)]"
        >
          {token.slice(1, -1)}
        </code>
      );
    } else if (token.startsWith("**")) {
      tokens.push(<strong key={key++} className="font-semibold">{token.slice(2, -2)}</strong>);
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
  return (
    <div className="my-2.5 overflow-hidden rounded-2xl border border-white/15 bg-[#0D111A] text-[#E2E8F0]">
      <div className="flex items-center justify-between border-b border-white/10 bg-[#151B28] px-3.5 py-2 text-[11px] font-mono text-[#94A3B8]">
        <div className="flex items-center gap-2">
          <span className="flex gap-1">
            <span className="h-2 w-2 rounded-full bg-[#FF5F56]" />
            <span className="h-2 w-2 rounded-full bg-[#FFBD2E]" />
            <span className="h-2 w-2 rounded-full bg-[#27C93F]" />
          </span>
          <span>{(lang || "code").toUpperCase()}</span>
        </div>
        <button
          onClick={() => {
            navigator.clipboard?.writeText(code).catch(() => {});
            setCopied(true);
            setTimeout(() => setCopied(false), 1600);
          }}
          className="flex items-center gap-1 rounded-md px-2 py-0.5 hover:bg-white/10 hover:text-white transition"
        >
          {copied ? <Check className="h-3 w-3 text-emerald-300" /> : <Copy className="h-3 w-3" />}
          {copied ? "Copied" : "Copy"}
        </button>
      </div>
      <pre className="overflow-x-auto p-3.5 text-[13px] leading-relaxed font-mono">
        <code>{code}</code>
      </pre>
    </div>
  );
}

function ChartCard({ raw }: { raw: string }) {
  try {
    const parsed = JSON.parse(raw) as {
      title?: string;
      unit?: string;
      items?: Array<{ label: string; value: number }>;
    };
    const items = parsed.items ?? [];
    if (!items.length) return <CodeBlock lang="json" code={raw} />;
    const maxVal = Math.max(...items.map((x) => Number(x.value) || 0), 1);

    return (
      <div className="my-2.5 rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface-strong)] p-4 space-y-3">
        <div className="flex items-center gap-2 font-semibold text-sm">
          <BarChart3 className="h-4 w-4 text-[var(--primary)]" />
          <span>{parsed.title ?? "Data Summary"}</span>
        </div>
        <div className="space-y-2.5">
          {items.map((it, i) => {
            const pct = Math.max(4, Math.min(100, ((Number(it.value) || 0) / maxVal) * 100));
            return (
              <div key={i} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span>{it.label}</span>
                  <span className="font-mono font-semibold text-[var(--primary)]">
                    {it.value}{parsed.unit ?? ""}
                  </span>
                </div>
                <div className="h-2.5 w-full overflow-hidden rounded-full bg-[var(--surface-variant)]">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-[#2563EB] to-[#0EA5E9] transition-all duration-700"
                    style={{ width: `${pct}%` }}
                  />
                </div>
              </div>
            );
          })}
        </div>
      </div>
    );
  } catch {
    return <CodeBlock lang="json" code={raw} />;
  }
}

export function MarkdownView({ content }: { content: string }) {
  const parts = content.split(/(```[\s\S]*?```)/g);

  return (
    <div className="space-y-2 text-[14.5px] leading-relaxed break-words">
      {parts.map((part, idx) => {
        if (part.startsWith("```") && part.endsWith("```")) {
          const inner = part.slice(3, -3);
          const firstNl = inner.indexOf("\n");
          const lang = firstNl >= 0 ? inner.slice(0, firstNl).trim().toLowerCase() : "";
          const code = firstNl >= 0 ? inner.slice(firstNl + 1).replace(/\n$/, "") : inner;
          if (lang === "chart") return <ChartCard key={idx} raw={code} />;
          return <CodeBlock key={idx} lang={lang} code={code} />;
        }

        const lines = part.split("\n");
        const nodes: ReactNode[] = [];
        let i = 0;
        while (i < lines.length) {
          const line = lines[i].trimEnd();
          const trimmed = line.trim();
          if (!trimmed) { i++; continue; }

          // GFM Table
          if (trimmed.includes("|") && i + 1 < lines.length && /^\|?[\s:-]+\|[\s|:-]+$/.test(lines[i + 1].trim())) {
            const splitRow = (r: string) => r.trim().replace(/^\|/, "").replace(/\|$/, "").split("|").map((c) => c.trim());
            const headers = splitRow(trimmed);
            i += 2;
            const rows: string[][] = [];
            while (i < lines.length && lines[i].trim().includes("|") && lines[i].trim()) {
              rows.push(splitRow(lines[i]));
              i++;
            }
            nodes.push(
              <div key={`tbl-${i}`} className="my-2 overflow-x-auto rounded-2xl border border-[var(--border-subtle)] bg-[var(--surface-strong)]">
                <table className="w-full text-left text-xs tabular-nums">
                  <thead className="bg-[var(--primary-soft)] font-semibold">
                    <tr>{headers.map((h, hi) => <th key={hi} className="px-3 py-2.5">{h.replace(/\*\*/g, "")}</th>)}</tr>
                  </thead>
                  <tbody>
                    {rows.map((r, ri) => (
                      <tr key={ri} className="border-t border-[var(--border-subtle)] even:bg-[var(--surface-variant)]/35">
                        {headers.map((_, ci) => <td key={ci} className="px-3 py-2">{renderInline(r[ci] ?? "")}</td>)}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            );
            continue;
          }

          if (trimmed.startsWith(">")) {
            nodes.push(
              <div key={i} className="my-1.5 rounded-r-xl border-l-4 border-[var(--primary)] bg-[var(--primary-soft)]/50 px-3.5 py-2 text-sm">
                {renderInline(trimmed.replace(/^>\s*/, ""))}
              </div>
            );
          } else if (/^###\s+/.test(line)) {
            nodes.push(<h4 key={i} className="pt-1 font-bold text-[15px]">{renderInline(line.replace(/^###\s+/, ""))}</h4>);
          } else if (/^##\s+/.test(line)) {
            nodes.push(<h3 key={i} className="pt-1.5 font-bold text-[16px]">{renderInline(line.replace(/^##\s+/, ""))}</h3>);
          } else if (/^#\s+/.test(line)) {
            nodes.push(<h2 key={i} className="pt-1.5 font-bold text-[17px]">{renderInline(line.replace(/^#\s+/, ""))}</h2>);
          } else if (/^[-*]\s+/.test(trimmed)) {
            nodes.push(
              <div key={i} className="flex gap-2 pl-1">
                <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-[var(--primary)]" />
                <span>{renderInline(trimmed.replace(/^[-*]\s+/, ""))}</span>
              </div>
            );
          } else if (/^\d+\.\s+/.test(trimmed)) {
            const m = trimmed.match(/^(\d+\.)\s+(.*)$/);
            nodes.push(
              <div key={i} className="flex gap-2 pl-1">
                <span className="shrink-0 font-mono text-xs font-semibold text-[var(--primary)] pt-0.5">{m?.[1]}</span>
                <span>{renderInline(m?.[2] ?? "")}</span>
              </div>
            );
          } else {
            nodes.push(<p key={i}>{renderInline(line)}</p>);
          }
          i++;
        }
        return <div key={idx} className="space-y-1.5">{nodes}</div>;
      })}
    </div>
  );
}
