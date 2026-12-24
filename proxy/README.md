# Harakat Tashkeel — Free AI Repair Proxy (Cloudflare Worker)

Proxy ringan **gratis** untuk fitur **Hybrid AI Repair** di aplikasi **Harakat Tashkeel Android** agar pengguna awam bisa menikmati perbaikan AI **tanpa perlu memasukkan API key sendiri (BYOK)**.

> **Catatan keamanan:**
> - Endpoint ini **dikunci khusus** untuk perbaikan harakat array kata Arab `{ i, w, ctx }` (maks 45 kata/batch, wajib mengandung aksara Arab, prompt dikunci di server). Tidak bisa disalahgunakan sebagai chatbot umum.
> - **Vision AI OCR** tetap menggunakan Tesseract offline (gratis) atau BYOK di aplikasi.
> - Jangan pernah commit API key ke repo. Semua key disimpan di **Cloudflare Secrets**.

---

## Urutan Auto-Fallback Provider Gratis Resmi
1. **Google Gemini Flash** (`GEMINI_API_KEY`) — akurasi bahasa Arab terbaik
2. **Groq** (`GROQ_API_KEY`) — inferensi sangat cepat
3. **OpenRouter `:free`** (`OPENROUTER_API_KEY`) — auto-router model gratis
4. **Cloudflare Workers AI** (binding `AI`) — cadangan terakhir gratis **10.000 Neurons/hari** tanpa API key tambahan!

Jika satu provider kena limit `429`, error `5xx`, atau JSON tidak valid, Worker otomatis melompat ke provider berikutnya.

---

## Opsi 1: Deploy 5 Menit via CLI (`wrangler`)

### 1. Login ke Cloudflare
```bash
cd proxy
npx wrangler login
```

### 2. Deploy Worker
```bash
npx wrangler deploy
```
Setelah selesai, catat URL Worker Anda, misalnya:
`https://harakat-tashkeel-proxy.<subdomain>.workers.dev`

### 3. Tambahkan API Key Gratis Resmi (Opsional tapi sangat disarankan)
Dapatkan key gratis resmi dari provider berikut (tanpa kartu kredit untuk free tier):
- **Gemini:** https://aistudio.google.com/apikey
- **Groq:** https://console.groq.com/keys
- **OpenRouter:** https://openrouter.ai/keys

Masukkan ke Cloudflare Secrets:
```bash
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put GROQ_API_KEY
npx wrangler secret put OPENROUTER_API_KEY
```
*(Minimal 0 key pun tetap jalan karena Workers AI sudah di-bind di `wrangler.toml`, tapi menambah Gemini/Groq membuat hasil Arab jauh lebih akurat.)*

### 4. Uji Endpoint
```bash
curl https://harakat-tashkeel-proxy.<subdomain>.workers.dev/health
```
Uji perbaikan kata:
```bash
curl -X POST https://harakat-tashkeel-proxy.<subdomain>.workers.dev/repair \
  -H "Content-Type: application/json" \
  -d '{"mode":"FULL","lastMark":true,"words":[{"i":0,"w":"كتاب","ctx":"قرات كتاب جديد"}]}'
```

---

## Opsi 2: Deploy via Dashboard Cloudflare (Tanpa CLI / Node.js)

1. Buka [dash.cloudflare.com](https://dash.cloudflare.com) → **Workers & Pages** → **Create** → **Create Worker**.
2. Beri nama misalnya `harakat-tashkeel-proxy`, lalu klik **Deploy**.
3. Klik **Edit code**, ganti seluruh isi dengan file [`src/index.js`](./src/index.js), lalu klik **Deploy**.
4. Masuk ke **Settings** → **Bindings** → **Add** → pilih **Workers AI** → nama variable: `AI` → **Save**.
5. Masuk ke **Settings** → **Variables and Secrets** → tambahkan Secret (tipe *Secret*):
   - `GEMINI_API_KEY`
   - `GROQ_API_KEY`
   - `OPENROUTER_API_KEY`
6. (Opsional) Tambahkan *Text variable* jika ingin mengganti model tanpa edit kode:
   - `GEMINI_MODEL` (default: `gemini-3.5-flash-lite,gemini-3.1-flash-lite,gemini-2.5-flash`)
   - `GROQ_MODEL` (default: `qwen/qwen3.8-27b,openai/gpt-oss-20b`)
   - `OPENROUTER_MODEL` (default: `openrouter/free`)
   - `CF_AI_MODEL` (default: `@cf/meta/llama-3.3-70b-instruct-fp8-fast`)
   - `RATE_LIMIT_PER_MIN` (default: `20`)
   - `RATE_LIMIT_PER_DAY` (default: `300`)

---

## Hubungkan ke Aplikasi Android

Ada 2 cara:
1. **Otomatis saat build APK di GitHub Actions (untuk pengguna awam):**
   Buka repo GitHub → **Settings** → **Secrets and variables** → **Actions** → **Variables** → buat variable baru bernama `FREE_AI_PROXY_URL` dengan nilai URL Worker Anda (tanpa `/` di akhir). Release APK berikutnya otomatis sudah membawa URL ini sehingga pengguna langsung pakai tanpa pengaturan apa pun.
2. **Manual di dalam aplikasi:**
   Buka **Pengaturan** → bagian **Perbaikan AI (Hybrid)** → mode **Gratis Bawaan** → buka **Pengaturan Lanjutan** → tempel URL Worker → **Simpan**.

---

## Tips Produksi (Opsional)
- **Rate limit global lintas datacenter:** Buat KV namespace (`npx wrangler kv namespace create RATE_LIMIT_KV`), lalu aktifkan blok `[[kv_namespaces]]` di `wrangler.toml`.
- **Perubahan model free tier:** Ketersediaan model gratis Groq/OpenRouter/Gemini dapat berubah sewaktu-waktu. Perbarui saja `GEMINI_MODEL`, `GROQ_MODEL`, atau `OPENROUTER_MODEL` di `wrangler.toml` / Dashboard tanpa perlu membangun ulang APK Android.
