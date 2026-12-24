# Harakat Tashkeel Android

Aplikasi Android native (**Kotlin + Jetpack Compose + Material 3**) untuk memberi harakat (tashkeel) teks Arab secara **100% offline** menggunakan model neural **Ichkil ONNX v0.3.0**, dilengkapi **OCR foto kitab (Tesseract offline + opsi Vision AI BYOK)**, mode **Hybrid AI Repair**, dan ekspor `.txt` / `.md` / `.docx` / `.pdf`.

## Fitur Utama
- **100% Offline Diacritizer:** Bundled **Ichkil ONNX v0.3.0 (MIT)** via `onnxruntime-android` dengan dukungan 4 mode (`Harakat Lengkap`, `Ringkas`, `Hapus Harakat`, `Normalisasi`) dan toggle `I'rab`.
- **Kata Interaktif & Confidence Check:** Ketuk kata mana saja pada hasil untuk melihat alternatif top-K neural lengkap dengan `%` keyakinan, keypad harakat manual, serta tombol **Kembalikan (Revert)**. Kata `< 75%` confidence ditandai garis bawah putus-putus amber.
- **OCR Foto & Gambar (Ganda):**
  - **Tesseract Offline** (`ara.traineddata` via `tesseract4android`) — gratis & tanpa internet.
  - **Vision AI (BYOK)** (`Gemini` / `OpenAI-compatible`) — untuk foto kitab miring, noise, atau tulisan tangan.
  - Termasuk **CameraX**, pemilihan **Galeri**, dan **crop area teks** interaktif.
- **Default 100% Full Offline (Opt-In AI):** Saat pertama kali dipasang, aplikasi berjalan penuh secara offline (**Ichkil Offline** + **Tesseract Offline**) tanpa mengirim teks ke server dan tanpa memakai kuota/token. Fitur **Perbaikan AI (Opsional)** hanya aktif jika pengguna menyalakan saklarnya sendiri di *Pengaturan*.
- **Hybrid AI Repair (Opsional: Gratis Bawaan / BYOK):** Saat diaktifkan oleh pengguna, Ichkil berjalan offline lebih dulu dan hanya kata yang ditandai kurang yakin/rusak OCR yang dikirim ke **Cloudflare Worker proxy** gratis (`proxy/`) dengan auto-fallback resmi (`Gemini Flash → Groq → OpenRouter :free → Cloudflare Workers AI`), tanpa perlu API key. Pengguna mahir tetap bisa memakai API key sendiri (**BYOK**) di *Pengaturan Lanjutan* (API key dienkripsi lokal memakai `AndroidKeyStore`). Lihat panduan deploy 5 menit di [`proxy/README.md`](./proxy/README.md).
- **Dokumen & Riwayat:** Impor `.txt`, `.md`, `.docx`, `.pdf`; ekspor & bagikan `.txt`, `.md`, `.docx`, `.pdf` (native RTL dengan font `Amiri`); terima teks langsung lewat menu Share Android (`ACTION_SEND`).
- **UI Material 3 Bilingual (ID/EN):** Terinspirasi Google Translate Android dengan tombol bulat Kamera di tengah bar bawah, mode Gelap/Terang/Sistem, serta font `Amiri` & `Plus Jakarta Sans`.

## Build & Unduh APK
APK dibangun otomatis melalui **GitHub Actions** (`.github/workflows/android-build.yml`), yang otomatis mengunduh:
- `model.onnx` & `config.json` dari `ichkil/ichkil` (`v0.3.0`, terverifikasi SHA-256)
- `ara.traineddata` dari `tesseract-ocr/tessdata_fast`
- Font `Amiri` & `Plus Jakarta Sans`

Unduh APK terbaru dari halaman **Releases** repository ini:
- **`arm64-v8a`** — direkomendasikan untuk hampir semua HP Android modern (64-bit, ukuran paling kecil).
- **`armeabi-v7a`** — untuk HP Android lama (32-bit).
- **`x86_64`** — untuk emulator / perangkat x86_64.

## Lisensi & Atribusi
- Kode aplikasi: MIT License (`LICENSE`)
- Ichkil ONNX v0.3.0: MIT License
- Tesseract & `tessdata_fast`: Apache 2.0 License
- Font `Amiri` & `Plus Jakarta Sans`: SIL Open Font License (OFL)
