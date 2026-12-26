// Real keyless public API integrations (zero API keys required).
// All calls use strict allowlisted HTTPS origins, timeouts, and safe error handling.

export type PublicToolId =
  | "weather"
  | "wikipedia"
  | "dictionary"
  | "exchange_rate"
  | "hacker_news"
  | "crypto"
  | "country"
  | "holidays"
  | "books"
  | "advice";

export interface PublicToolResult {
  tool: PublicToolId;
  source: string;
  sourceUrl: string;
  title: string;
  summary: string;
  data: unknown;
  fetchedAt: string;
}

export const PUBLIC_TOOL_CATALOG = [
  {
    id: "weather" as PublicToolId,
    name: "Weather & Forecast",
    provider: "Open-Meteo (No Key)",
    description: "Current weather & 3-day forecast for any city worldwide.",
    exampleQuery: "New Delhi",
  },
  {
    id: "wikipedia" as PublicToolId,
    name: "Wikipedia Knowledge",
    provider: "Wikimedia REST API",
    description: "Instant factual summaries with thumbnails and links.",
    exampleQuery: "Zero trust security",
  },
  {
    id: "dictionary" as PublicToolId,
    name: "Dictionary",
    provider: "Free Dictionary API",
    description: "Definitions, phonetics, examples & synonyms.",
    exampleQuery: "resilient",
  },
  {
    id: "exchange_rate" as PublicToolId,
    name: "Currency Rates",
    provider: "Frankfurter (ECB Data)",
    description: "Live exchange conversion (e.g., USD to INR).",
    exampleQuery: "USD:INR",
  },
  {
    id: "hacker_news" as PublicToolId,
    name: "Tech News",
    provider: "Hacker News API",
    description: "Top live engineering, AI & security headlines.",
    exampleQuery: "top",
  },
  {
    id: "crypto" as PublicToolId,
    name: "Crypto Prices",
    provider: "CoinGecko Public API",
    description: "Live Bitcoin, Ethereum & Solana prices in USD & INR.",
    exampleQuery: "bitcoin,ethereum,solana",
  },
  {
    id: "country" as PublicToolId,
    name: "Country Facts",
    provider: "REST Countries API",
    description: "Capital, currency, population, languages & flag.",
    exampleQuery: "India",
  },
  {
    id: "holidays" as PublicToolId,
    name: "Public Holidays",
    provider: "Nager.Date API",
    description: "Upcoming public holidays by ISO country code.",
    exampleQuery: "IN",
  },
  {
    id: "books" as PublicToolId,
    name: "Book Search",
    provider: "Open Library API",
    description: "Find books, authors, and publication years.",
    exampleQuery: "atomic habits",
  },
  {
    id: "advice" as PublicToolId,
    name: "Daily Perspective",
    provider: "Advice Slip API",
    description: "Short calm daily advice snippet.",
    exampleQuery: "today",
  },
];

async function fetchJsonWithTimeout(url: string, timeoutMs = 6500): Promise<unknown> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, {
      signal: controller.signal,
      headers: {
        "User-Agent": "AddyAssist/1.0 (https://github.com/Anoopkumard12220/AddyAssist)",
        Accept: "application/json",
      },
    });
    if (!res.ok) {
      throw new Error(`Upstream API returned HTTP ${res.status}`);
    }
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

const WMO_CODES: Record<number, string> = {
  0: "Clear sky",
  1: "Mainly clear",
  2: "Partly cloudy",
  3: "Overcast",
  45: "Foggy",
  48: "Depositing rime fog",
  51: "Light drizzle",
  53: "Moderate drizzle",
  55: "Dense drizzle",
  61: "Slight rain",
  63: "Moderate rain",
  65: "Heavy rain",
  71: "Slight snow",
  73: "Moderate snow",
  75: "Heavy snow",
  80: "Rain showers",
  81: "Moderate rain showers",
  82: "Heavy rain showers",
  95: "Thunderstorm",
  96: "Thunderstorm with hail",
};

export async function runPublicTool(
  tool: PublicToolId,
  rawQuery?: string
): Promise<PublicToolResult> {
  const query = (rawQuery ?? "").trim().slice(0, 120);
  const fetchedAt = new Date().toISOString();

  switch (tool) {
    case "weather": {
      const city = query || "New Delhi";
      const geo = (await fetchJsonWithTimeout(
        `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(city)}&count=1&language=en&format=json`
      )) as {
        results?: Array<{
          name: string;
          country?: string;
          admin1?: string;
          latitude: number;
          longitude: number;
          timezone?: string;
        }>;
      };
      const place = geo.results?.[0];
      if (!place) {
        throw new Error(`Location "${city}" not found on Open-Meteo Geocoding.`);
      }
      const forecast = (await fetchJsonWithTimeout(
        `https://api.open-meteo.com/v1/forecast?latitude=${place.latitude}&longitude=${place.longitude}&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=3`
      )) as {
        current?: {
          temperature_2m: number;
          relative_humidity_2m: number;
          apparent_temperature: number;
          wind_speed_10m: number;
          weather_code: number;
        };
        daily?: {
          time: string[];
          temperature_2m_max: number[];
          temperature_2m_min: number[];
          weather_code: number[];
        };
      };
      const c = forecast.current;
      const cond = c ? WMO_CODES[c.weather_code] ?? `Code ${c.weather_code}` : "Unknown";
      const label = [place.name, place.admin1, place.country].filter(Boolean).join(", ");
      const dailyList = (forecast.daily?.time ?? []).map((date, i) => ({
        date,
        minC: forecast.daily?.temperature_2m_min[i],
        maxC: forecast.daily?.temperature_2m_max[i],
        condition: WMO_CODES[forecast.daily?.weather_code[i] ?? -1] ?? "Clear",
      }));
      return {
        tool,
        source: "Open-Meteo",
        sourceUrl: "https://open-meteo.com/",
        title: `Weather in ${label}`,
        summary: c
          ? `${label}: ${c.temperature_2m}°C (feels like ${c.apparent_temperature}°C), ${cond}, humidity ${c.relative_humidity_2m}%, wind ${c.wind_speed_10m} km/h.`
          : `Weather data unavailable for ${label}.`,
        data: { location: label, current: c, condition: cond, forecast: dailyList },
        fetchedAt,
      };
    }

    case "wikipedia": {
      const topic = query || "Artificial intelligence";
      const searchRes = (await fetchJsonWithTimeout(
        `https://en.wikipedia.org/w/api.php?action=opensearch&search=${encodeURIComponent(topic)}&limit=1&namespace=0&format=json`
      )) as [string, string[]];
      const titleMatch = searchRes[1]?.[0] || topic;
      const data = (await fetchJsonWithTimeout(
        `https://en.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(titleMatch.replace(/\s+/g, "_"))}`
      )) as {
        title?: string;
        description?: string;
        extract?: string;
        thumbnail?: { source?: string };
        content_urls?: { desktop?: { page?: string } };
      };
      return {
        tool,
        source: "Wikipedia",
        sourceUrl:
          data.content_urls?.desktop?.page ??
          `https://en.wikipedia.org/wiki/${encodeURIComponent(titleMatch)}`,
        title: data.title ?? titleMatch,
        summary: data.extract ?? data.description ?? "No summary available.",
        data: {
          title: data.title,
          description: data.description,
          extract: data.extract,
          thumbnail: data.thumbnail?.source ?? null,
        },
        fetchedAt,
      };
    }

    case "dictionary": {
      const word = (query || "resilient").split(/\s+/)[0].replace(/[^a-zA-Z-]/g, "");
      if (!word) throw new Error("Provide a valid English word.");
      const entries = (await fetchJsonWithTimeout(
        `https://api.dictionaryapi.dev/api/v2/entries/en/${encodeURIComponent(word.toLowerCase())}`
      )) as Array<{
        word: string;
        phonetic?: string;
        meanings?: Array<{
          partOfSpeech: string;
          definitions: Array<{ definition: string; example?: string }>;
          synonyms?: string[];
        }>;
      }>;
      const first = entries[0];
      const meanings = (first?.meanings ?? []).slice(0, 3).map((m) => ({
        partOfSpeech: m.partOfSpeech,
        definition: m.definitions[0]?.definition ?? "",
        example: m.definitions[0]?.example ?? null,
        synonyms: (m.synonyms ?? []).slice(0, 5),
      }));
      return {
        tool,
        source: "Free Dictionary API",
        sourceUrl: "https://dictionaryapi.dev/",
        title: first?.word ?? word,
        summary: meanings
          .map((m) => `(${m.partOfSpeech}) ${m.definition}`)
          .join(" | "),
        data: { word: first?.word, phonetic: first?.phonetic ?? null, meanings },
        fetchedAt,
      };
    }

    case "exchange_rate": {
      // Accepts "USD:INR", "USD to INR", "100 USD INR", or defaults to USD:INR
      const cleaned = query.toUpperCase().replace(/\bTO\b/g, " ").replace(/[:/,]/g, " ");
      const amountMatch = cleaned.match(/(\d+(?:\.\d+)?)/);
      const amount = amountMatch ? Math.min(Math.max(Number(amountMatch[1]), 0.01), 1_000_000_000) : 1;
      const codes = cleaned.match(/\b[A-Z]{3}\b/g) ?? [];
      const from = codes[0] || "USD";
      const to = codes[1] || (from === "INR" ? "USD" : "INR");
      if (from === to) {
        return {
          tool,
          source: "Frankfurter (ECB)",
          sourceUrl: "https://www.frankfurter.app/",
          title: `${from} to ${to}`,
          summary: `${amount} ${from} = ${amount} ${to}`,
          data: { amount, from, to, converted: amount, rate: 1, date: fetchedAt.slice(0, 10) },
          fetchedAt,
        };
      }
      const fx = (await fetchJsonWithTimeout(
        `https://api.frankfurter.app/latest?amount=${amount}&from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`
      )) as {
        amount: number;
        base: string;
        date: string;
        rates: Record<string, number>;
      };
      const converted = fx.rates[to];
      return {
        tool,
        source: "Frankfurter (ECB)",
        sourceUrl: "https://www.frankfurter.app/",
        title: `${from} → ${to}`,
        summary: `${fx.amount} ${fx.base} = ${converted} ${to} (ECB rate date: ${fx.date}).`,
        data: {
          amount: fx.amount,
          from: fx.base,
          to,
          converted,
          rate: converted ? Number((converted / fx.amount).toFixed(4)) : null,
          date: fx.date,
        },
        fetchedAt,
      };
    }

    case "hacker_news": {
      const ids = (await fetchJsonWithTimeout(
        "https://hacker-news.firebaseio.com/v0/topstories.json"
      )) as number[];
      const topIds = ids.slice(0, 6);
      const stories = (
        await Promise.all(
          topIds.map(async (id) => {
            try {
              const s = (await fetchJsonWithTimeout(
                `https://hacker-news.firebaseio.com/v0/item/${id}.json`,
                4000
              )) as {
                id: number;
                title?: string;
                url?: string;
                score?: number;
                by?: string;
                descendants?: number;
              };
              return {
                id: s.id,
                title: s.title ?? "Untitled",
                url: s.url ?? `https://news.ycombinator.com/item?id=${s.id}`,
                score: s.score ?? 0,
                comments: s.descendants ?? 0,
                by: s.by ?? "",
              };
            } catch {
              return null;
            }
          })
        )
      ).filter((x): x is NonNullable<typeof x> => x !== null);

      return {
        tool,
        source: "Hacker News",
        sourceUrl: "https://news.ycombinator.com/",
        title: "Top Tech Headlines",
        summary: stories.map((s, i) => `${i + 1}. ${s.title} (${s.score} pts)`).join("\n"),
        data: { stories },
        fetchedAt,
      };
    }

    case "crypto": {
      const coinsRaw = (query || "bitcoin,ethereum,solana")
        .toLowerCase()
        .replace(/[^a-z0-9,-]/g, "")
        .slice(0, 80);
      const coins = coinsRaw || "bitcoin,ethereum,solana";
      const prices = (await fetchJsonWithTimeout(
        `https://api.coingecko.com/api/v3/simple/price?ids=${encodeURIComponent(coins)}&vs_currencies=usd,inr&include_24hr_change=true`
      )) as Record<string, { usd?: number; inr?: number; usd_24h_change?: number }>;
      const items = Object.entries(prices).map(([id, val]) => ({
        id,
        usd: val.usd ?? null,
        inr: val.inr ?? null,
        change24h: val.usd_24h_change !== undefined ? Number(val.usd_24h_change.toFixed(2)) : null,
      }));
      return {
        tool,
        source: "CoinGecko",
        sourceUrl: "https://www.coingecko.com/",
        title: "Live Crypto Prices",
        summary: items
          .map(
            (i) =>
              `${i.id}: $${i.usd ?? "N/A"} / ₹${i.inr ?? "N/A"}${i.change24h !== null ? ` (${i.change24h >= 0 ? "+" : ""}${i.change24h}%)` : ""}`
          )
          .join(" | "),
        data: { coins: items },
        fetchedAt,
      };
    }

    case "country": {
      const country = query || "India";
      const list = (await fetchJsonWithTimeout(
        `https://restcountries.com/v3.1/name/${encodeURIComponent(country)}?fields=name,capital,region,population,currencies,languages,flags`
      )) as Array<{
        name?: { common?: string; official?: string };
        capital?: string[];
        region?: string;
        population?: number;
        currencies?: Record<string, { name?: string; symbol?: string }>;
        languages?: Record<string, string>;
        flags?: { png?: string; svg?: string };
      }>;
      const c = list[0];
      if (!c) throw new Error(`Country "${country}" not found.`);
      const currencies = Object.entries(c.currencies ?? {}).map(
        ([code, v]) => `${code} (${v.name ?? ""})`
      );
      const languages = Object.values(c.languages ?? {});
      return {
        tool,
        source: "REST Countries",
        sourceUrl: "https://restcountries.com/",
        title: c.name?.common ?? country,
        summary: `${c.name?.common ?? country} — Capital: ${c.capital?.join(", ") || "N/A"}, Region: ${c.region ?? "N/A"}, Population: ${(c.population ?? 0).toLocaleString("en-US")}, Currency: ${currencies.join(", ")}.`,
        data: {
          name: c.name?.common,
          officialName: c.name?.official,
          capital: c.capital ?? [],
          region: c.region,
          population: c.population,
          currencies,
          languages,
          flagUrl: c.flags?.svg ?? c.flags?.png ?? null,
        },
        fetchedAt,
      };
    }

    case "holidays": {
      const code = (query || "IN").toUpperCase().replace(/[^A-Z]/g, "").slice(0, 2) || "IN";
      const list = (await fetchJsonWithTimeout(
        `https://date.nager.at/api/v3/NextPublicHolidays/${encodeURIComponent(code)}`
      )) as Array<{ date: string; localName: string; name: string }>;
      const upcoming = list.slice(0, 6);
      return {
        tool,
        source: "Nager.Date",
        sourceUrl: "https://date.nager.at/",
        title: `Upcoming Holidays (${code})`,
        summary: upcoming.length
          ? upcoming.map((h) => `${h.date}: ${h.name}`).join(" | ")
          : `No upcoming public holiday data found for ${code}.`,
        data: { countryCode: code, holidays: upcoming },
        fetchedAt,
      };
    }

    case "books": {
      const q = query || "atomic habits";
      const res = (await fetchJsonWithTimeout(
        `https://openlibrary.org/search.json?q=${encodeURIComponent(q)}&limit=5&fields=title,author_name,first_publish_year,key`
      )) as {
        docs?: Array<{
          title?: string;
          author_name?: string[];
          first_publish_year?: number;
          key?: string;
        }>;
      };
      const books = (res.docs ?? []).map((b) => ({
        title: b.title ?? "Untitled",
        authors: b.author_name?.slice(0, 2) ?? ["Unknown"],
        year: b.first_publish_year ?? null,
        url: b.key ? `https://openlibrary.org${b.key}` : "https://openlibrary.org/",
      }));
      return {
        tool,
        source: "Open Library",
        sourceUrl: "https://openlibrary.org/",
        title: `Books matching "${q}"`,
        summary: books.map((b) => `${b.title} by ${b.authors.join(", ")}${b.year ? ` (${b.year})` : ""}`).join(" | "),
        data: { books },
        fetchedAt,
      };
    }

    case "advice": {
      const res = (await fetchJsonWithTimeout("https://api.adviceslip.com/advice")) as {
        slip?: { id?: number; advice?: string };
      };
      const advice = res.slip?.advice ?? "Take one steady step forward.";
      return {
        tool,
        source: "Advice Slip API",
        sourceUrl: "https://api.adviceslip.com/",
        title: "Daily Perspective",
        summary: advice,
        data: { id: res.slip?.id, advice },
        fetchedAt,
      };
    }
  }
}

export function isPublicToolId(value: string): value is PublicToolId {
  return PUBLIC_TOOL_CATALOG.some((t) => t.id === value);
}

/**
 * Lightweight deterministic intent detector that fetches real public-API data
 * to ground AI replies when the user asks live factual questions.
 */
export async function detectAndFetchLiveContext(
  latestUserMessage: string
): Promise<PublicToolResult[]> {
  const text = latestUserMessage.trim();
  const lower = text.toLowerCase();
  const jobs: Array<Promise<PublicToolResult | null>> = [];

  const safeRun = (tool: PublicToolId, q: string) =>
    runPublicTool(tool, q).catch(() => null);

  // Weather intent (English + Hinglish: mausam / weather / temperature)
  const weatherMatch = text.match(
    /(?:weather|temperature|forecast|mausam)\s+(?:in|at|of|for|mein)?\s*([a-zA-Z\s]{2,40})/i
  );
  if (weatherMatch?.[1]) {
    jobs.push(safeRun("weather", weatherMatch[1].replace(/[?.!]+$/, "").trim()));
  }

  // Exchange rate intent (e.g., "100 USD to INR", "EUR/INR rate")
  const fxMatch = text.match(
    /\b(\d+(?:\.\d+)?\s*)?(USD|INR|EUR|GBP|JPY|AED|CAD|AUD|SGD)\s*(?:to|in|\/|:)\s*(USD|INR|EUR|GBP|JPY|AED|CAD|AUD|SGD)\b/i
  );
  if (fxMatch) {
    jobs.push(safeRun("exchange_rate", fxMatch[0]));
  }

  // Crypto intent
  if (/\b(bitcoin|btc|ethereum|eth|solana|sol|crypto price)\b/i.test(lower)) {
    const coins: string[] = [];
    if (/\b(bitcoin|btc)\b/i.test(lower)) coins.push("bitcoin");
    if (/\b(ethereum|eth)\b/i.test(lower)) coins.push("ethereum");
    if (/\b(solana|sol)\b/i.test(lower)) coins.push("solana");
    jobs.push(safeRun("crypto", coins.join(",") || "bitcoin,ethereum,solana"));
  }

  // Hacker News / tech news intent
  if (/\b(hacker news|tech news|latest tech|top tech stories)\b/i.test(lower)) {
    jobs.push(safeRun("hacker_news", "top"));
  }

  // Dictionary intent
  const dictMatch = text.match(/^(?:define|meaning of|what does)\s+([a-zA-Z-]{2,30})(?:\s+mean)?[?.!]*$/i);
  if (dictMatch?.[1]) {
    jobs.push(safeRun("dictionary", dictMatch[1]));
  }

  // Wikipedia intent
  const wikiMatch = text.match(/(?:wikipedia|wiki)\s+(?:for|about|on)?\s*([a-zA-Z0-9\s-]{2,60})/i);
  if (wikiMatch?.[1]) {
    jobs.push(safeRun("wikipedia", wikiMatch[1].replace(/[?.!]+$/, "").trim()));
  }

  if (jobs.length === 0) return [];
  const results = await Promise.all(jobs.slice(0, 2));
  return results.filter((r): r is PublicToolResult => r !== null);
}
