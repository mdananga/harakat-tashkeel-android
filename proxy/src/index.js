/**
 * Harakat Tashkeel — Free Hybrid AI Repair Proxy (Cloudflare Worker)
 *
 * Security & abuse controls:
 * - Only accepts POST /repair with strict schema { mode, lastMark, words: [{ i, w, ctx }] }.
 * - Server-locked Arabic diacritization prompt (cannot be overridden by clients).
 * - Rejects non-Arabic payloads, oversized bodies, and batches > 45 words.
 * - Per-client rate limiting (in-memory by default, optional KV binding for global limits).
 * - Auto-fallback across official free tiers:
 *     1. Google Gemini Flash (GEMINI_API_KEY)
 *     2. Groq (GROQ_API_KEY)
 *     3. OpenRouter :free router/models (OPENROUTER_API_KEY)
 *     4. Cloudflare Workers AI binding (env.AI — free 10k Neurons/day, no key needed)
 *
 * Zero external npm dependencies. Works both with `wrangler deploy` and direct copy-paste
 * into the Cloudflare Workers Dashboard editor.
 */

const MAX_BODY_BYTES = 32 * 1024;
const MAX_WORDS = 45;
const MAX_WORD_LEN = 80;
const MAX_CTX_LEN = 200;
const MAX_FIX_LEN = 120;
const PROVIDER_TIMEOUT_MS = 18_000;
const ARABIC_CHAR_RE = /[\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF]/;

// In-memory rate-limit windows (best-effort per isolate; add RATE_LIMIT_KV for strict global limits).
const minuteBuckets = new Map();
const dayBuckets = new Map();
let geminiKeyCursor = 0;

export default {
  async fetch(request, env, ctx) {
    const cors = buildCorsHeaders(request, env);
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: cors });
    }

    if ((url.pathname === "/" || url.pathname === "/health") && request.method === "GET") {
      const geminiKeys = collectGeminiKeys(env);
      return jsonResponse(
        {
          ok: true,
          service: "harakat-tashkeel-repair-proxy",
          version: "1.0.1",
          providers: {
            gemini: geminiKeys.length > 0,
            geminiKeys: geminiKeys.length,
            groq: Boolean(env.GROQ_API_KEY?.trim()),
            openrouter: Boolean(env.OPENROUTER_API_KEY?.trim()),
            workersAi: Boolean(env.AI),
          },
          limits: {
            maxWords: MAX_WORDS,
            perMin: toPositiveInt(env.RATE_LIMIT_PER_MIN, 20),
            perDay: toPositiveInt(env.RATE_LIMIT_PER_DAY, 300),
          },
        },
        200,
        cors
      );
    }

    if (url.pathname !== "/repair") {
      return jsonResponse({ error: "Not found", code: "NOT_FOUND" }, 404, cors);
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed", code: "METHOD_NOT_ALLOWED" }, 405, cors);
    }

    // Optional shared app token check (disabled unless APP_CLIENT_TOKEN secret is set).
    const requiredToken = env.APP_CLIENT_TOKEN?.trim();
    if (requiredToken) {
      const provided = request.headers.get("X-App-Token")?.trim() || "";
      if (!timingSafeEqual(provided, requiredToken)) {
        return jsonResponse({ error: "Unauthorized", code: "UNAUTHORIZED" }, 401, cors);
      }
    }

    // Rate limit per client (IP + optional X-Install-Id so shared Wi-Fi networks don't collide).
    const clientKey = buildClientKey(request);
    const rate = await checkRateLimit(clientKey, env);
    if (!rate.allowed) {
      return jsonResponse(
        {
          error: "Too many repair requests. Please wait and try again.",
          code: "RATE_LIMITED",
          retryAfterSec: rate.retryAfterSec,
        },
        429,
        {
          ...cors,
          "Retry-After": String(rate.retryAfterSec),
        }
      );
    }

    // Validate Content-Type and body size.
    const contentType = request.headers.get("Content-Type") || "";
    if (!contentType.toLowerCase().includes("application/json")) {
      return jsonResponse({ error: "Content-Type must be application/json", code: "INVALID_CONTENT_TYPE" }, 415, cors);
    }

    let rawBody;
    try {
      rawBody = await readBodyWithLimit(request, MAX_BODY_BYTES);
    } catch {
      return jsonResponse({ error: "Request body too large", code: "PAYLOAD_TOO_LARGE" }, 413, cors);
    }

    let parsed;
    try {
      parsed = JSON.parse(rawBody);
    } catch {
      return jsonResponse({ error: "Invalid JSON body", code: "INVALID_JSON" }, 400, cors);
    }

    const validated = validateRepairRequest(parsed);
    if (!validated.ok) {
      return jsonResponse({ error: validated.error, code: "INVALID_REQUEST" }, 400, cors);
    }

    const systemPrompt = buildLockedSystemPrompt(validated.mode, validated.lastMark);
    const userPayload = JSON.stringify(validated.words);
    const allowedIndices = new Set(validated.words.map((item) => item.i));

    const providers = buildProviderQueue(env);
    if (providers.length === 0) {
      return jsonResponse(
        {
          error: "No AI providers are configured on this proxy yet.",
          code: "NO_PROVIDERS_CONFIGURED",
        },
        503,
        cors
      );
    }

    const errors = [];
    for (const provider of providers) {
      const label = provider.label || `${provider.name}:${provider.model}`;
      try {
        const result = await provider.run(systemPrompt, userPayload);
        const fixes = parseAndFilterFixes(result.text, allowedIndices);
        if (fixes === null) {
          errors.push(`${label} returned invalid JSON array`);
          continue;
        }
        console.log(
          JSON.stringify({
            event: "repair_ok",
            provider: provider.name,
            model: provider.model,
            slot: label,
            tokens: result.tokens || 0,
            words: validated.words.length,
          })
        );
        return jsonResponse(
          {
            fixes,
            provider: provider.name,
            model: provider.model,
            tokens: result.tokens || 0,
          },
          200,
          cors
        );
      } catch (err) {
        const msg = err instanceof Error ? err.message : String(err);
        errors.push(`${label} -> ${msg.slice(0, 140)}`);
      }
    }

    console.warn("All providers failed:", errors.join(" | "));
    return jsonResponse(
      {
        error: "All free AI providers are temporarily busy or unavailable. Try again shortly or use BYOK.",
        code: "ALL_PROVIDERS_FAILED",
      },
      503,
      cors
    );
  },
};

function buildLockedSystemPrompt(mode, lastMark) {
  let modeRule;
  if (mode === "REDUCED") {
    modeRule = "Apply reduced/essential Arabic harakat only (shadda, tanwin, disambiguating vowels).";
  } else if (lastMark) {
    modeRule = "Apply full Arabic harakat including accurate final-letter i'rab.";
  } else {
    modeRule = "Apply full Arabic harakat inside each word, omitting final-letter i'rab.";
  }

  return (
    "You are an expert Arabic proofreader and linguist. " +
    "You will receive a JSON array of ONLY the Arabic words that an offline neural diacritizer (Ichkil) flagged with low confidence, missing harakat, or typo/OCR issues, each with short context (ctx). " +
    "For each item {i, w, ctx}: fix any typo/OCR error if present and diacritize w accurately using ctx. " +
    `${modeRule} ` +
    "If w is a valid proper noun, loanword, or already correct, return it accurately vocalized or unchanged. " +
    'Return ONLY a strict JSON array: [{"i":0,"f":"fixed_word"}]. No explanations, no markdown fences, no extra text.'
  );
}

function validateRepairRequest(input) {
  if (!input || typeof input !== "object" || Array.isArray(input)) {
    return { ok: false, error: "Request body must be a JSON object." };
  }

  const rawMode = typeof input.mode === "string" ? input.mode.trim().toUpperCase() : "FULL";
  if (rawMode !== "FULL" && rawMode !== "REDUCED") {
    return { ok: false, error: 'Field "mode" must be "FULL" or "REDUCED".' };
  }

  const lastMark = typeof input.lastMark === "boolean" ? input.lastMark : true;

  if (!Array.isArray(input.words) || input.words.length === 0) {
    return { ok: false, error: 'Field "words" must be a non-empty array.' };
  }
  if (input.words.length > MAX_WORDS) {
    return { ok: false, error: `Batch exceeds maximum of ${MAX_WORDS} words.` };
  }

  const sanitized = [];
  const seen = new Set();
  for (let pos = 0; pos < input.words.length; pos++) {
    const item = input.words[pos];
    if (!item || typeof item !== "object") {
      return { ok: false, error: `Invalid item at index ${pos}.` };
    }
    const i = item.i;
    if (!Number.isInteger(i) || i < 0 || i > 1000) {
      return { ok: false, error: `Invalid word index "i" at position ${pos}.` };
    }
    if (seen.has(i)) {
      return { ok: false, error: `Duplicate index "${i}".` };
    }
    seen.add(i);

    const w = typeof item.w === "string" ? item.w.trim() : "";
    if (!w || w.length > MAX_WORD_LEN) {
      return { ok: false, error: `Invalid word "w" at index ${i}.` };
    }
    if (!ARABIC_CHAR_RE.test(w)) {
      return { ok: false, error: `Word at index ${i} must contain Arabic script.` };
    }

    const ctx = typeof item.ctx === "string" ? item.ctx.trim().slice(0, MAX_CTX_LEN) : "";
    sanitized.push({ i, w, ctx });
  }

  return { ok: true, mode: rawMode, lastMark, words: sanitized };
}

function collectGeminiKeys(env) {
  const keys = [];
  const seen = new Set();
  const pushRaw = (raw) => {
    if (typeof raw !== "string") return;
    for (const part of raw.split(/[\s,]+/)) {
      const k = part.trim();
      if (k && !seen.has(k)) {
        seen.add(k);
        keys.push(k);
      }
    }
  };

  pushRaw(env.GEMINI_API_KEY);
  pushRaw(env.GEMINI_API_KEYS);
  for (let i = 1; i <= 10; i++) {
    pushRaw(env[`GEMINI_API_KEY_${i}`]);
  }
  const extra = Object.keys(env)
    .filter((name) => /^GEMINI_API_KEY_\d+$/.test(name) && Number(name.slice(15)) > 10)
    .sort((a, b) => Number(a.slice(15)) - Number(b.slice(15)));
  for (const name of extra) {
    pushRaw(env[name]);
  }
  return keys;
}

function buildProviderQueue(env) {
  const queue = [];

  // 1. Google Gemini Flash (official free tier, round-robin + failover across all configured keys)
  const geminiKeys = collectGeminiKeys(env);
  if (geminiKeys.length > 0) {
    const startIdx = geminiKeyCursor % geminiKeys.length;
    geminiKeyCursor = (geminiKeyCursor + 1) % 1_000_000;
    const rotatedKeys = [];
    for (let offset = 0; offset < geminiKeys.length; offset++) {
      const idx = (startIdx + offset) % geminiKeys.length;
      rotatedKeys.push({ key: geminiKeys[idx], label: `k${idx + 1}` });
    }

    const models = splitModels(env.GEMINI_MODEL, "gemini-3.5-flash-lite,gemini-3.1-flash-lite,gemini-2.5-flash");
    for (const model of models) {
      for (const entry of rotatedKeys) {
        queue.push({
          name: "gemini",
          model,
          label: `gemini(${entry.label}):${model}`,
          run: (sys, user) => callGemini(entry.key, model, sys, user),
        });
      }
    }
  }

  // 2. Groq (official free tier)
  const groqKey = env.GROQ_API_KEY?.trim();
  if (groqKey) {
    const models = splitModels(env.GROQ_MODEL, "qwen/qwen3.8-27b,openai/gpt-oss-20b");
    for (const model of models) {
      queue.push({
        name: "groq",
        model,
        run: (sys, user) =>
          callOpenAiCompatible({
            endpoint: "https://api.groq.com/openai/v1/chat/completions",
            apiKey: groqKey,
            model,
            systemPrompt: sys,
            userPayload: user,
          }),
      });
    }
  }

  // 3. OpenRouter :free router / models
  const openRouterKey = env.OPENROUTER_API_KEY?.trim();
  if (openRouterKey) {
    const models = splitModels(env.OPENROUTER_MODEL, "openrouter/free");
    for (const model of models) {
      queue.push({
        name: "openrouter",
        model,
        run: (sys, user) =>
          callOpenAiCompatible({
            endpoint: "https://openrouter.ai/api/v1/chat/completions",
            apiKey: openRouterKey,
            model,
            systemPrompt: sys,
            userPayload: user,
            extraHeaders: {
              "HTTP-Referer": "https://github.com/mdananga/harakat-tashkeel-android",
              "X-Title": "Harakat Tashkeel Android",
            },
          }),
      });
    }
  }

  // 4. Cloudflare Workers AI binding (free 10,000 Neurons/day, zero external API key needed)
  if (env.AI && typeof env.AI.run === "function") {
    const cfModels = splitModels(env.CF_AI_MODEL, "@cf/meta/llama-3.3-70b-instruct-fp8-fast");
    for (const model of cfModels) {
      queue.push({
        name: "workers-ai",
        model,
        run: (sys, user) => callWorkersAi(env.AI, model, sys, user),
      });
    }
  }

  return queue;
}

async function callGemini(apiKey, model, systemPrompt, userPayload) {
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
    model
  )}:generateContent?key=${encodeURIComponent(apiKey)}`;

  const body = {
    systemInstruction: { parts: [{ text: systemPrompt }] },
    contents: [{ role: "user", parts: [{ text: userPayload }] }],
    generationConfig: {
      temperature: 0.1,
      responseMimeType: "application/json",
    },
  };

  const res = await fetchWithTimeout(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });

  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const msg = data?.error?.message || `HTTP ${res.status}`;
    throw new Error(msg);
  }

  const parts = data?.candidates?.[0]?.content?.parts || [];
  const text = parts.map((p) => (typeof p?.text === "string" ? p.text : "")).join("");
  const tokens = Number(data?.usageMetadata?.totalTokenCount || 0);
  if (!text.trim()) throw new Error("Empty response");
  return { text, tokens };
}

async function callOpenAiCompatible({ endpoint, apiKey, model, systemPrompt, userPayload, extraHeaders = {} }) {
  const res = await fetchWithTimeout(endpoint, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${apiKey}`,
      ...extraHeaders,
    },
    body: JSON.stringify({
      model,
      temperature: 0.1,
      messages: [
        { role: "system", content: systemPrompt },
        { role: "user", content: userPayload },
      ],
    }),
  });

  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const msg = data?.error?.message || `HTTP ${res.status}`;
    throw new Error(msg);
  }

  const text = data?.choices?.[0]?.message?.content;
  const tokens = Number(data?.usage?.total_tokens || 0);
  if (typeof text !== "string" || !text.trim()) throw new Error("Empty response");
  return { text, tokens };
}

async function callWorkersAi(aiBinding, model, systemPrompt, userPayload) {
  const out = await aiBinding.run(model, {
    messages: [
      { role: "system", content: systemPrompt },
      { role: "user", content: userPayload },
    ],
    temperature: 0.1,
    max_tokens: 1024,
  });

  const text =
    typeof out === "string"
      ? out
      : typeof out?.response === "string"
      ? out.response
      : typeof out?.choices?.[0]?.message?.content === "string"
      ? out.choices[0].message.content
      : "";

  const tokens = Number(out?.usage?.total_tokens || 0);
  if (!text.trim()) throw new Error("Empty response");
  return { text, tokens };
}

function parseAndFilterFixes(rawText, allowedIndices) {
  const cleaned = String(rawText || "")
    .trim()
    // Strip <think>...</think> reasoning blocks if an open-weight model emits them.
    .replace(/<think>[\s\S]*?<\/think>/gi, "")
    .replace(/^```(?:json)?\s*/i, "")
    .replace(/\s*```$/i, "")
    .trim();

  const start = cleaned.indexOf("[");
  const end = cleaned.lastIndexOf("]");
  if (start === -1 || end < start) {
    return null;
  }

  let arr;
  try {
    arr = JSON.parse(cleaned.slice(start, end + 1));
  } catch {
    return null;
  }
  if (!Array.isArray(arr)) return null;

  const out = [];
  for (const el of arr) {
    if (!el || typeof el !== "object") continue;
    const i = el.i;
    const f = typeof el.f === "string" ? el.f.trim() : "";
    if (!Number.isInteger(i) || !allowedIndices.has(i)) continue;
    if (!f || f.length > MAX_FIX_LEN) continue;
    out.push({ i, f });
  }
  return out;
}

function splitModels(raw, fallback) {
  return String(raw || fallback)
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
}

function buildClientKey(request) {
  const ip = request.headers.get("CF-Connecting-IP") || request.headers.get("X-Forwarded-For") || "unknown";
  const installId = (request.headers.get("X-Install-Id") || "").trim().replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 48);
  return installId ? `${ip}:${installId}` : ip;
}

async function checkRateLimit(clientKey, env) {
  const perMin = toPositiveInt(env.RATE_LIMIT_PER_MIN, 20);
  const perDay = toPositiveInt(env.RATE_LIMIT_PER_DAY, 300);
  const now = Date.now();
  const minWindow = Math.floor(now / 60_000);
  const dayWindow = new Date(now).toISOString().slice(0, 10);

  if (env.RATE_LIMIT_KV && typeof env.RATE_LIMIT_KV.get === "function") {
    const mk = `m:${minWindow}:${clientKey}`;
    const dk = `d:${dayWindow}:${clientKey}`;
    const [mRaw, dRaw] = await Promise.all([env.RATE_LIMIT_KV.get(mk), env.RATE_LIMIT_KV.get(dk)]);
    const mCount = Number(mRaw || 0);
    const dCount = Number(dRaw || 0);
    if (mCount >= perMin) return { allowed: false, retryAfterSec: 60 };
    if (dCount >= perDay) return { allowed: false, retryAfterSec: 3600 };
    await Promise.all([
      env.RATE_LIMIT_KV.put(mk, String(mCount + 1), { expirationTtl: 120 }),
      env.RATE_LIMIT_KV.put(dk, String(dCount + 1), { expirationTtl: 90_000 }),
    ]);
    return { allowed: true, retryAfterSec: 0 };
  }

  // Fallback in-memory buckets with periodic cleanup.
  pruneMap(minuteBuckets, minWindow);
  pruneMap(dayBuckets, dayWindow);

  const mKey = `${minWindow}:${clientKey}`;
  const dKey = `${dayWindow}:${clientKey}`;
  const mCount = (minuteBuckets.get(mKey) || 0) + 1;
  const dCount = (dayBuckets.get(dKey) || 0) + 1;

  if (mCount > perMin) return { allowed: false, retryAfterSec: 60 };
  if (dCount > perDay) return { allowed: false, retryAfterSec: 3600 };

  minuteBuckets.set(mKey, mCount);
  dayBuckets.set(dKey, dCount);
  return { allowed: true, retryAfterSec: 0 };
}

function pruneMap(map, currentWindow) {
  if (map.size < 250) return;
  const prefix = `${currentWindow}:`;
  for (const key of map.keys()) {
    if (!key.startsWith(prefix)) map.delete(key);
  }
}

async function readBodyWithLimit(request, maxBytes) {
  const lenHeader = Number(request.headers.get("Content-Length") || 0);
  if (lenHeader > maxBytes) {
    throw new Error("Body exceeds limit");
  }
  const text = await request.text();
  if (new TextEncoder().encode(text).byteLength > maxBytes) {
    throw new Error("Body exceeds limit");
  }
  return text;
}

async function fetchWithTimeout(url, options) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), PROVIDER_TIMEOUT_MS);
  try {
    return await fetch(url, { ...options, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

function buildCorsHeaders(request, env) {
  const configured = (env.ALLOWED_ORIGINS || "*").trim();
  const origin = request.headers.get("Origin") || "*";
  const allowOrigin = configured === "*" ? "*" : configured.split(",").map((s) => s.trim()).includes(origin) ? origin : "null";
  return {
    "Access-Control-Allow-Origin": allowOrigin,
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, X-Install-Id, X-App-Token",
    "Access-Control-Max-Age": "86400",
  };
}

function jsonResponse(body, status, extraHeaders = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...extraHeaders,
    },
  });
}

function toPositiveInt(raw, fallback) {
  const n = Number(raw);
  return Number.isInteger(n) && n > 0 ? n : fallback;
}

function timingSafeEqual(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}
