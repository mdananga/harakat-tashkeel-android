<div align="center">

# Harakat Tashkeel Android

**Aplikasi Android pemberi harakat (tashkeel) Arab gundul 100% offline, dengan OCR foto kitab dan perbaikan AI opsional.**

*Open-source offline Arabic diacritizer (tashkeel / harakat) Android app with Tesseract Arabic OCR, interactive word correction, and optional Hybrid AI repair.*

<p>
  <a href="https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/harakat-tashkeel-v1.0.4-arm64-v8a.apk">
    <img src="https://img.shields.io/badge/Download_APK-v1.0.4_(Most_Phones)-0D6E6E?style=for-the-badge&logo=android&logoColor=white" alt="Download Harakat Tashkeel Android APK v1.0.4 arm64-v8a - offline Arabic diacritizer and pemberi harakat" />
  </a>
</p>

<p>
  <a href="https://github.com/mdananga/harakat-tashkeel-android/releases/latest">
    <img src="https://img.shields.io/github/v/release/mdananga/harakat-tashkeel-android?label=Release&color=0D6E6E" alt="Latest release of Harakat Tashkeel Android" />
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-3DDC84?logo=android&logoColor=white" alt="Android 7.0+ (API 24+)" />
  <img src="https://img.shields.io/badge/Default-100%25%20Offline-1F6F5B" alt="100% Offline by default" />
  <a href="./LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License" />
  </a>
</p>

<p>
  <a href="#unduh-apk-mudah"><strong>Unduh APK (Mudah)</strong></a> &nbsp;|&nbsp;
  <a href="#tampilan-aplikasi">Tampilan Aplikasi</a> &nbsp;|&nbsp;
  <a href="#bahasa-indonesia">Bahasa Indonesia</a> &nbsp;|&nbsp;
  <a href="#english">English</a>
</p>

</div>

---

## Unduh APK (Mudah)

Tidak perlu bingung dengan menu GitHub. **Langsung ketuk tombol hijau di atas** atau pilih link di bawah ini sesuai HP Anda:

| Jenis HP | Link Download Langsung | Ukuran | Keterangan |
| :--- | :--- | :---: | :--- |
| **HP Android modern (disarankan)** | [**Download APK `arm64-v8a` (v1.0.4)**](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/harakat-tashkeel-v1.0.4-arm64-v8a.apk) | 35,1 MB | Cocok untuk hampir semua HP Android keluaran sekarang (64-bit). |
| HP Android lama | [Download APK `armeabi-v7a` (v1.0.4)](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/harakat-tashkeel-v1.0.4-armeabi-v7a.apk) | 34,4 MB | Untuk HP Android lama (32-bit). |
| Emulator PC / Laptop | [Download APK `x86_64` (v1.0.4)](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/harakat-tashkeel-v1.0.4-x86_64.apk) | 36,1 MB | Untuk emulator Android di komputer. |

Cek juga [Halaman Rilis Terbaru](https://github.com/mdananga/harakat-tashkeel-android/releases/latest) dan file verifikasi [`SHA256SUMS.txt`](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/SHA256SUMS.txt).

### Cara Pasang APK di HP Android (Langkah Singkat)

1. **Ketuk link download di atas** (jika ragu, pilih `arm64-v8a`). Bila browser menampilkan peringatan *"File mungkin berbahaya"*, itu pesan standar untuk APK di luar Play Store. Ketuk **Tetap download**.
2. **Buka file APK** yang sudah selesai diunduh melalui notifikasi browser atau aplikasi **File / Unduhan**.
3. **Izinkan instalasi:** jika muncul pesan *"Demi keamanan, ponsel tidak diizinkan menginstal aplikasi tidak dikenal"*, ketuk **Pengaturan**, aktifkan **Izinkan dari sumber ini**, lalu kembali dan ketuk **Instal**.
4. **Google Play Protect:** karena aplikasi ini dirilis gratis dan open source di luar Google Play (debug-signed), Play Protect bisa menampilkan peringatan *"Aplikasi tidak dikenal"*. Ketuk **Detail selengkapnya** lalu **Tetap instal**.
5. **Selesai.** Saat pertama dibuka, aplikasi langsung siap dipakai **100% offline** tanpa login dan tanpa API key.

> *Catatan untuk HP lama/baru:* Jika muncul error *"Aplikasi tidak terinstal"* saat memilih `arm64-v8a`, coba download versi `armeabi-v7a`.

---

## Tampilan Aplikasi

| Beranda (Default Offline) | OCR Foto Kitab & Crop | Hasil Interaktif |
| :---: | :---: | :---: |
| <img src="./docs/screenshots/01-home-offline.jpg" alt="Harakat Tashkeel Android home screen in 100% offline Arabic diacritizer mode (beranda offline)" width="240" /> | <img src="./docs/screenshots/02-camera-ocr.jpg" alt="Camera OCR screen for scanning printed Arabic book pages with crop frame and Tesseract Offline" width="240" /> | <img src="./docs/screenshots/03-result-interactive.jpg" alt="Interactive vocalized Arabic result (hasil harakat) with low-confidence underlines and copy, share, export buttons" width="240" /> |
| Mode bawaan tanpa internet memakai Ichkil ONNX v0.3.0. | Pindai kitab dari kamera atau galeri, geser area crop, lalu baca teks. | Hasil berharakat lengkap dengan aksi Salin, Bagikan, Ekspor, dan Ke Input. |

| Koreksi Kata & Keypad Harakat | Pengaturan (ID/EN & AI Opsional) |
| :---: | :---: |
| <img src="./docs/screenshots/04-pilih-harakat.jpg" alt="Word harakat picker bottom sheet (Pilih Harakat) showing neural alternatives, confidence score, and manual harakat keypad" width="240" /> | <img src="./docs/screenshots/05-pengaturan.jpg" alt="App settings screen for English/Indonesian UI, theme, default OCR engine, and optional AI repair" width="240" /> |
| Ketuk kata untuk melihat alternatif, persen keyakinan, tombol Kembalikan, dan keypad manual. | Atur bahasa (ID/EN), tema (Sistem/Terang/Gelap), OCR default, dan opsi AI gratis atau BYOK. |

*Pratinjau di atas merupakan ilustrasi antarmuka aplikasi berdasarkan desain Material 3 Harakat Tashkeel Android.*

---

## Bahasa Indonesia

**Harakat Tashkeel Android** adalah aplikasi pemberi harakat (tashkeel / syakal) otomatis untuk teks Arab gundul yang dibangun dengan **Kotlin, Jetpack Compose, dan Material 3**. Cocok untuk santri, pelajar bahasa Arab, mahasiswa, pengajar, maupun peneliti yang sering membaca atau menyusun teks Arab dan kitab kuning di HP Android.

### Fitur Utama

- **Pemberi Harakat 100% Offline:** Memakai model neural **Ichkil ONNX v0.3.0** (`onnxruntime-android`) langsung di perangkat. Tersedia 4 mode (`Harakat Lengkap`, `Ringkas`, `Hapus Harakat`, `Normalisasi`) dan saklar `I'rab`.
- **Koreksi Kata Interaktif:** Ketuk kata mana saja di hasil berharakat untuk melihat kandidat alternatif beserta persen keyakinan (`%`), mengedit memakai keypad harakat manual, atau menekan **Kembalikan**. Kata dengan keyakinan di bawah `75%` ditandai garis bawah putus-putus warna amber.
- **OCR Foto Kitab & Gambar (Ganda):**
  - **Tesseract Offline** (`ara.traineddata` via `tesseract4android`), gratis dan jalan tanpa internet untuk teks cetak Arab yang jelas.
  - **Vision AI (BYOK)** (`Gemini` / `OpenAI-compatible`) sebagai opsi untuk foto kitab miring, kurang fokus, atau tulisan tangan.
  - Dilengkapi **CameraX**, pemilihan gambar dari **Galeri**, dan **bingkai crop** interaktif.
- **Default 100% Full Offline (AI Bersifat Opt-In):** Saat pertama kali dipasang, tidak ada teks yang dikirim ke server mana pun. Fitur **Perbaikan AI (Hybrid Repair)** hanya berjalan jika Anda mengaktifkannya sendiri di **Pengaturan**.
- **Hybrid AI Repair (Gratis Bawaan atau BYOK):** Saat diaktifkan, Ichkil offline tetap berjalan lebih dulu. Hanya kata yang kurang yakin atau hasil OCR rusak yang dikirim ke proxy resmi Cloudflare Worker (`proxy/`, `v1.0.1`) dengan rotasi multi-key & fallback (`Gemini Flash` -> `Groq` -> `OpenRouter :free` -> `Cloudflare Workers AI`). Pengguna tingkat lanjut juga dapat memasukkan API key sendiri (**BYOK**), yang dienkripsi lokal memakai `AndroidKeyStore`. Panduan deploy proxy mandiri ada di [`proxy/README.md`](./proxy/README.md).
- **Impor, Ekspor, dan Berbagi Dokumen:** Mendukung impor dan ekspor `.txt`, `.md`, `.docx`, serta `.pdf` (layout Arab RTL native dengan font `Amiri`). Aplikasi juga menerima teks langsung dari menu **Bagikan (Share)** Android (`ACTION_SEND`).
- **Tampilan Material 3 Bilingual (ID/EN):** Mode Terang, Gelap, atau ikuti Sistem; tombol Kamera bulat di bilah bawah; serta tipografi `Amiri` dan `Plus Jakarta Sans`.

---

## English

**Harakat Tashkeel Android** is a native open-source Android app (**Kotlin, Jetpack Compose, Material 3**) for **offline Arabic diacritization (tashkeel / harakat / vowelization)**. It pairs the bundled **Ichkil ONNX v0.3.0** neural diacritizer with **Tesseract Arabic OCR**, interactive word-level editing, RTL document export, and optional **Hybrid AI Repair**.

### Easy APK Download (Non-Technical Users)

- **Most Android phones (64-bit, recommended):** [Download `harakat-tashkeel-v1.0.4-arm64-v8a.apk` (35.1 MB)](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/harakat-tashkeel-v1.0.4-arm64-v8a.apk)
- **Older Android phones (32-bit):** [Download `harakat-tashkeel-v1.0.4-armeabi-v7a.apk` (34.4 MB)](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/harakat-tashkeel-v1.0.4-armeabi-v7a.apk)
- **Android emulators (`x86_64`):** [Download `harakat-tashkeel-v1.0.4-x86_64.apk` (36.1 MB)](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/harakat-tashkeel-v1.0.4-x86_64.apk)

All releases and checksums: [Latest Release](https://github.com/mdananga/harakat-tashkeel-android/releases/latest) | [`SHA256SUMS.txt`](https://github.com/mdananga/harakat-tashkeel-android/releases/download/v1.0.4/SHA256SUMS.txt)

*Install note:* Allow "Install unknown apps" for your browser when prompted. Because the release APK is debug-signed outside Google Play, Play Protect may show an "Unknown app" warning; select **More details** then **Install anyway**.

### Key Features

- **100% Offline Arabic Diacritization:** Runs **Ichkil ONNX v0.3.0 (MIT)** locally via `onnxruntime-android` with 4 modes (`Full Harakat`, `Short / Minimal`, `Remove Harakat`, `Normalize`) and an `I'rab` toggle.
- **Interactive Word Inspection & Manual Keypad:** Tap any Arabic word in the output to inspect top-K alternatives with confidence percentages, insert harakat manually, or revert changes. Low-confidence words (`< 75%`) are marked with a dashed amber underline.
- **Dual Arabic OCR Pipeline:** Offline **Tesseract** (`ara.traineddata` via `tesseract4android`) is enabled by default for printed Arabic text. An optional **Vision AI (BYOK)** mode (`Gemini` / `OpenAI-compatible`) handles skewed pages, noisy scans, or handwriting. Includes **CameraX**, gallery import, and interactive crop handles.
- **Offline-First Privacy:** On first launch, everything stays on-device with zero network requests. **AI Repair** is opt-in from **Settings**.
- **Optional Hybrid AI Repair (Free Proxy or BYOK):** When enabled, Ichkil runs first and only low-confidence or broken OCR tokens are sent to the official Cloudflare Worker proxy (`proxy/`, `v1.0.1`) with multi-key round-robin and provider fallback (`Gemini Flash` -> `Groq` -> `OpenRouter :free` -> `Cloudflare Workers AI`). Power users can configure BYOK keys encrypted locally with `AndroidKeyStore`. See [`proxy/README.md`](./proxy/README.md) to self-host.
- **Document Import, Export & Share Sheet:** Import and export `.txt`, `.md`, `.docx`, and native RTL `.pdf` files rendered with the `Amiri` font. Accepts Arabic text directly from Android's Share menu (`ACTION_SEND`).
- **Bilingual Material 3 UI (ID/EN):** Supports Indonesian and English interfaces, Light/Dark/System themes, and `Amiri` + `Plus Jakarta Sans` typography.

---

## Build dari Source / Build from Source

APK dibangun otomatis menggunakan **GitHub Actions** ([`.github/workflows/android-build.yml`](./.github/workflows/android-build.yml)). Pipeline ini otomatis mengunduh aset berikut saat proses build:

- `model.onnx` dan `config.json` dari `ichkil/ichkil` (`v0.3.0`, terverifikasi SHA-256)
- `ara.traineddata` dari `tesseract-ocr/tessdata_fast`
- Font `Amiri` dan `Plus Jakarta Sans`

Struktur utama repository:

- `app/` : kode sumber aplikasi Android native (Kotlin + Jetpack Compose + Material 3)
- `proxy/` : Cloudflare Worker opsional untuk Hybrid AI Repair gratis (`v1.0.1`)
- `docs/screenshots/` : aset pratinjau antarmuka untuk dokumentasi

## Lisensi & Atribusi / License & Attribution

- Kode aplikasi: MIT License ([`LICENSE`](./LICENSE))
- Ichkil ONNX v0.3.0: MIT License
- Tesseract & `tessdata_fast`: Apache 2.0 License
- Font `Amiri` & `Plus Jakarta Sans`: SIL Open Font License (OFL)
