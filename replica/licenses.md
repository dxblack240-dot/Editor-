# Audit Lisensi Pustaka & Model AI On-Device

Semua pemrosesan video/audio berjalan lokal di perangkat HP tanpa API berbayar dan tanpa mengunggah video ke server.

| Komponen | Peran | Lisensi | Catatan Komersial / Distribusi |
|---|---|---|---|
| **Jetpack Media3** (`exoplayer`, `transformer`, `effect`, `ui`) | Edit, preview, teks overlay & ekspor MP4 | **Apache-2.0** | Bebas dipakai & didistribusikan (sertakan atribusi lisensi). |
| **AndroidX WorkManager** (`work-runtime-ktx`) | Proses latar belakang (progress, batal, retry) | **Apache-2.0** | Bebas dipakai & didistribusikan. |
| **whisper.cpp** (NDK / JNI) | Transkripsi ucapan on-device | **MIT** | Bebas dipakai & dimodifikasi; butuh build CMake `libwhisper_jni.so` (arm64-v8a). |
| **Model Whisper GGML (`tiny`, `base`, `base-id`)** | Bobot model pengenal suara multibahasa & ID | **MIT** | Bebas dipakai & didistribusikan. Disimpan lokal setelah diunduh sekali. |
| **MediaPipe Image Segmenter** *(Tahap berikutnya)* | Hapus latar / cutout orang | **Apache-2.0** | Bebas dipakai; cek lisensi file `.tflite` spesifik saat bundling. |
| **Google ML Kit Face Detection** *(Tahap berikutnya)* | Deteksi wajah on-device | **Google APIs / ML Kit Terms of Service** | Gratis on-device, namun binari Google tertutup (bukan open-source). Cantumkan atribusi Google Play Services bila diperlukan. |
| **RNNoise** *(Tahap berikutnya)* | Pengurang noise audio | **BSD-3-Clause** | Bebas dipakai & didistribusikan dengan mencantumkan copyright BSD. |
| **Android TextToSpeech** *(Sudah ada dasar)* | Narasi teks-ke-suara bawaan | **Android Platform (Apache-2.0)** | Suara TTS mengikuti mesin bawaan vendor HP (Google/Samsung); ketersediaan suara `id-ID` bergantung pada perangkat. |
| **Room / Compose / Coroutines** | Penyimpanan lokal, UI, async | **Apache-2.0** | Bebas dipakai & didistribusikan. |

## Catatan Privasi
- Video, foto, rekaman mikrofon, dan transkrip **tidak pernah diunggah** ke server mana pun.
- Server Cloudflare Workers (`worker/`) hanya menghosting UI web statis, manifest model Whisper MIT, dan proxy AI teks opsional.
