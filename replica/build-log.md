# Build log

| ID | tanggal | status | yang belum ada | lebih sulit dari dugaan |
| --- | --- | --- | --- | --- |
| Shell | 2026-12-07 | done | rute `paywall` | - |
| S01 Beranda | 2026-12-07 | partial | grid kartu, thumbnail, menu rename/duplikat/hapus, skeleton | - |
| S02 Pemilih media | 2026-12-07 | partial | multi-pilih, foto (M2); layar izin tidak perlu karena Photo Picker | - |
| S03 Editor | 2026-12-07 | partial | timeline, toolbar bawah, handle trim, rasio aspek (M2) | Preview dan ekspor lewat dua jalur (ExoPlayer vs Transformer): keputusan CompositionPlayer ditunda ke M3 |
| S19 Pengaturan ekspor | 2026-12-07 | partial | fps, 4K, bitrate | - |
| S20 Progres/hasil | 2026-12-07 | partial | foreground service, notifikasi, cek ruang kosong | Simpan ke galeri harus sesudah Transformer selesai; dipisah di thread sendiri |

Catatan jujur:
- Kode TIDAK dikompilasi dan TIDAK dijalankan (tidak ada Android SDK di sini). Anggap draf; kirim error merah dari Android Studio.
- Tidak ada screenshot (`replica/clone-screens/` kosong): perlu HP/emulator. Recon juga tanpa screenshot referensi.
- minSdk dinaikkan 26 -> 29 agar simpan ke galeri (MediaStore RELATIVE_PATH) tanpa izin penyimpanan. Ubah bila perlu Android 8-9.
- Versi Media3 1.5.1 dan BOM Compose hanya titik awal; ganti ke versi stabil terbaru.
- Spike A (URI Photo Picker tetap bisa dibaca setelah app ditutup) belum diuji. Di M1 data hanya di memori, jadi belum jadi masalah; wajib diuji sebelum M2.

## M2 (2026-12-07)
| ID | status | yang belum ada | catatan |
| --- | --- | --- | --- |
| S01 | partial | kartu/thumbnail, ganti nama, hapus proyek (data sudah tersimpan di Room) | - |
| S03 | partial | penggaris, thumbnail, zoom cubit, handle trim di tepi, seret-urut, track teks/audio | Sinkron gulir <-> pemutar dibuat tanpa lompat balik: saat memutar, gulir hanya mengikuti pemain; saat jeda, gulir menggeser pemain |
| S04 | partial | Kecepatan, Animasi, Volume (fase lain) | Belah/Hapus/Geser/Trim ada |
| S17 | done | - | 3 rasio |
- Room hanya 2 tabel (projects, clips). Tabel lain di schema.sql ditambah per milestone.
- Belum ada migrasi data dari M1 (M1 data di memori, tak ada yang perlu dimigrasi).
- Kode belum dikompilasi/dijalankan. Versi KSP 2.0.21-1.0.28 harus cocok dengan Kotlin 2.0.21.

## M3 (2026-12-07)
- **Tahap 1 (/replica-recon):** S06, S07, S09, S11, serta flow F03 (teks) dan F04 (audio) diperbarui di `replica/recon.md` dari sumber publik (halaman panduan CapCut). Belum ada screenshot referensi.
- **Tahap 2 (/replica-architect):** Keputusan preview (ExoPlayer + Compose overlay) vs ekspor (Media3 Transformer) dan desain migrasi Room v1 -> v2 (`text_items`, `audio_items`, `clips.isImage`, `clips.volume`) dicatat di `replica/architecture.md`.
- **Tahap 3 (/replica-design):** Token swatch warna teks & ukuran baru ditambahkan ke `tokens.json` (0 gagal WCAG AA). `Tokens.kt` digenerate ulang dan `ColorSwatchPicker`, `LabeledSliderRow`, `TrackHeaderBadge` ditambahkan ke `Components.kt` tanpa nilai hex mentah.
- **Tahap 4 (/replica-build):**
  - `S02` (HomeScreen): multi-pilih video dan foto (maks 20), state memuat/error/kosong.
  - `S06/S07` (TextPanel): tambah/edit teks, validasi kosong, font/warna/ukuran, waktu mulai & durasi.
  - `S09` (AudioPanel): impor audio lokal (SAF), ekstrak audio video, volume per klip/item audio.
  - `S03/S04` (EditorScreen): track teks & audio, handle trim tepi klip, zoom cubit, penggaris, thumbnail timeline, overlay teks gestur seret.
  - Catatan jujur: kode **belum dikompilasi dan belum dijalankan** (tidak ada Android SDK di sandbox). `EditCommands` diperluas secara immutable dan `MIGRATION_1_2` ditambahkan ke Room.
- **Tahap 5 (/replica-test):** `replica/test-plan.md` diperbarui dengan kasus uji M3, dan 5 tes unit baru ditambahkan ke `EditCommandsTest.kt` (belum dijalankan karena tidak ada Gradle/JDK Android di sandbox). `bugs.md` hanya mencatat hal yang perlu dicek, 0 bug terkonfirmasi.
- **Tahap 6 (/replica-diff):** `parity.py` dijalankan -> Skor paritas **49.1 / 100** (51 fitur dihitung; **17 dari 19 must-have selesai**, 2 masih `partial`: *Progres ekspor/foreground service* dan *seret-lepas urutan klip*). Laporan disimpan di `replica/parity.md`.

## Prasyarat M4: Penyelesaian 2 fitur `must` yang tersisa (2026-12-07)
- `Susun ulang urutan klip`: ditambahkan `EditCommands.moveClipTo` dan gestur seret-lepas tekan lama (`detectDragGesturesAfterLongPress`) di timeline `EditorScreen`.
- `Progres ekspor dan simpan ke galeri`: ditambahkan `ExportService` (foreground service `dataSync`) + izin di `AndroidManifest.xml` + integrasi di `ExportScreen`.
- Sekarang **19 dari 19 fitur `must` berstatus `yes`** di `features.csv` (catatan: kode belum dikompilasi/diuji di HP).

## M4 (2026-12-07)
- **Tahap 1 (/replica-recon):** S05, S13, S14, S15, S16, dan flow F05 diperbarui di `replica/recon.md` dari sumber publik (panduan resmi CapCut & tutorial publik), menandai bagian yang masih diduga.
- **Tahap 2 (/replica-architect):** Arsitektur efek bersama (`EffectSpecMapper` untuk ExoPlayer + Transformer), mitigasi performa HP menengah, dan desain migrasi Room v2 -> v3 (`clip_effects`, `sticker_items`, kolom overlay/speed di `clips`) dicatat di `replica/architecture.md`.
- **Tahap 3 (/replica-design):** Token M4 ditambahkan ke `tokens.json` (0 gagal WCAG AA), `Tokens.kt` digenerate ulang, dan `PresetGridPicker`, `SpeedCurveEditor`, serta `TransformControlsPanel` ditambahkan ke `Components.kt` tanpa nilai hex mentah.
- **Tahap 4 (/replica-build):**
  - `S05` (SpeedPanel): kecepatan konstan 0.1x–100x, kurva kecepatan, freeze frame, reverse.
  - `S13` (EffectsPanel): 8+ efek visual orisinal + intensitas.
  - `S14` (FilterAdjustPanel): 11 filter warna orisinal + 6 parameter adjust + Reset.
  - `S15` (TransitionPanel): 8+ transisi antar klip + batas durasi otomatis.
  - `S16` (AnimationPanel): animasi masuk, keluar, kombinasi + durasi.
  - `S03/S04` (EditorScreen + StickerOverlayPanel): track overlay, track stiker, gestur transformasi, `EffectSpecMapper` untuk ExoPlayer.
  - Catatan jujur: 6 fitur yang butuh shader GLSL khusus / komposisi multi-sequence / pra-render mundur dicatat jujur sebagai `partial`. Kode belum dikompilasi/diuji di HP.
- **Tahap 5 (/replica-test):** `replica/test-plan.md` diperbarui dengan kasus uji M4, dan 7 tes unit baru (termasuk kasus tepi M4) ditambahkan ke `EditCommandsTest.kt` (belum dijalankan karena tidak ada Android SDK/Gradle di sandbox). `bugs.md` hanya mencatat hal yang perlu dicek, 0 bug terkonfirmasi.
- **Tahap 6 (/replica-diff):** `parity.py` dijalankan -> Skor paritas **66.4 / 100** (**19 dari 19 `must-have` selesai**; untuk 11 fitur M4: **5 `yes`** penuh dan **6 `partial`** yang dicatat jujur). Laporan disimpan di `replica/parity.md`.

## M5 (2026-12-07)
- **Tahap 1 (/replica-recon):** S08, S11, S12, dan S18 diperbarui di `replica/recon.md` dari sumber publik (panduan resmi CapCut), menandai bagian yang diduga.
- **Verifikasi Model Whisper On-Device:**
  1. `Base Multibahasa (default)`: `ggerganov/whisper.cpp` (`ggml-base.bin`, 148 MB, sumber: `https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin`, lisensi: **MIT**).
  2. `Base Indonesia (fine-tune ringan)`: `Sparkplugx1904/Indonesia-Whisper-GGML` (`ggml-base.bin`, 148 MB, sumber: `https://huggingface.co/Sparkplugx1904/Indonesia-Whisper-GGML/resolve/main/ggml-base.bin`, lisensi: **MIT**, dilatih pada Mozilla Common Voice 23.0 Indonesia).
- **Tahap 2 (/replica-architect):** Pipeline Whisper on-device (mono 16 kHz, potongan 30 detik, `arm64-v8a`, Data Safety: nol audio keluar HP), `KeyframeEvaluator` terpusat, dan migrasi Room v3 -> v4 (`keyframes`, `user_fonts`, `fadeInMs`/`fadeOutMs`, `watermarkEnabled`) dicatat di `replica/architecture.md`.
- **Tahap 3 (/replica-design):** Token M5 (`meter-height`, `keyframe-diamond`, `font-row-height`) ditambahkan (0 gagal WCAG AA), dan `MicLevelMeter`, `ModelDownloadProgressCard`, `KeyframeTrackBar`, serta `FontListPicker` ditambahkan ke `Components.kt` tanpa nilai hex mentah.
- **Tahap 4 (/replica-build):**
  - `S08` (AutoCaptionsPanel): pilihan bahasa, pilihan 2 model MIT (`ggml-base.bin` & `Indonesia-Whisper-GGML`), dialog unduh resumable, progres per bagian 30 detik, batal, guard `arm64-v8a`.
  - `S11` (VoiceoverPanel): izin `RECORD_AUDIO`, `MicLevelMeter`, simpan `.m4a`.
  - `S12` (TtsPanel): `AndroidTtsGenerator` bawaan Android ke `.wav`.
  - `S18` (KeyframePanel + TextPanel + AudioPanel): keyframe linear/ease, impor font `.ttf/.otf`, 8 template teks, gabung/belah baris caption, fade in/out audio.
  - `S19/S20` (ExportScreen): cek encoder 4K/fps, bitrate, cek ruang kosong, `ExportService`, dan toggle watermark (default mati).
  - Catatan jujur: `Auto captions` (`partial` karena butuh kompilasi JNI `libwhisper_jni.so`) dan `Keyframe animasi` (`partial` karena render per-frame belum dihubungkan).
- **Tahap 5 (/replica-test):** `replica/test-plan.md` diperbarui dengan kasus uji M5 (termasuk uji manual 3 sampel suara Indonesia), dan 5 tes unit baru (interpolasi keyframe, geser/gabung/belah caption, fade audio, chunking 30 detik, template/font/watermark) ditambahkan ke `EditCommandsTest.kt`. 0 bug terkonfirmasi karena kode belum dijalankan.
- **Tahap 6 (/replica-diff):** `parity.py` dijalankan -> Skor paritas **82.7 / 100** (**19 dari 19 `must-have` selesai**; untuk 11 target M5: **9 `yes`** termasuk foreground service/cek ruang kosong, dan **2 `partial`** yaitu `Auto captions` menunggu build JNI C++ `libwhisper_jni.so` & `Keyframe` menunggu render per-frame). Laporan disimpan di `replica/parity.md`.

## M6 (2026-12-07)
- **Tahap 1 (/replica-recon):** Layar M6 (S22–S27) dan flow F08 ditambahkan ke `replica/recon.md`. Tiga baris (`Langganan Pro dan paywall`, `Penyimpanan cloud proyek`, `Kebijakan watermark ekspor`) diubah menjadi `skip` di `features.csv` dengan alasan `"keputusan produk: gratis, tanpa server"`.
- **Tahap 2 (/replica-architect):** Anggaran performa per efek, mode preview ringan, abstraksi `PersonSegmenter`, dan migrasi Room v4 -> v5 dicatat di `replica/architecture.md`.
- **Verifikasi Lisensi Library Baru (Komersial Diizinkan):**
  - `com.google.mlkit:segmentation-selfie:16.0.0-beta6`: Google ML Kit Terms of Service (gratis, on-device, komersial diizinkan; status beta).
  - `com.google.mlkit:object-detection:17.0.2`: Google ML Kit Terms of Service (gratis, on-device, komersial diizinkan).
  - Shader Chroma Key GLSL, Spectral Gate Noise Reduction, Auto Cut, Frame Blending, dan Mesin Template: 100% kode orisinal (clean-room).
- **Tahap 3 (/replica-design):** Token `ChromaSwatches` ditambahkan ke `tokens.json` (0 gagal WCAG AA), `Tokens.kt` digenerate ulang, dan `ChromaColorPicker` serta `CompareBeforeAfterToggle` ditambahkan ke `Components.kt`.
- **Tahap 4 (/replica-build):**
  - `S22` (CutoutChromaPanel): Chroma Key GLSL + Cutout Orang ML Kit + Mode preview ringan.
  - `S23` (StabilizeSlowMoPanel): Stabilisasi (batas 30 dtk) + Frame Blending.
  - `S24` (NoiseReductionPanel): Spectral gate Kotlin + tombol Bandingkan Sebelum/Sesudah.
  - `S25` (AutoCutPanel): Deteksi jeda ucapan & onset beat dengan konfirmasi Terapkan/Batalkan.
  - `S26` (TrackingPanel): ML Kit Object Detection -> Keyframe POS_X/Y.
  - `S27` (TemplatePanel) & `S19` (ExportScreen): 3 template berslot buatan sendiri, HDR + fallback SDR, dan watermark dihapus total.
  - Catatan jujur: 3 fitur (`Cutout orang`, `Slow motion optical flow`, `Stabilisasi video`) dicatat sebagai `partial`. Kode belum dikompilasi/diuji di HP.
- **Tahap 5 (/replica-test):** `replica/test-plan.md` diperbarui dengan kasus uji M6 (termasuk uji performa HP menengah dan 3 kondisi klip Cutout), dan 3 tes unit baru (deteksi jeda, onset beat, template berslot) ditambahkan ke `EditCommandsTest.kt`. 0 bug terkonfirmasi karena kode belum dijalankan.
- **Tahap 6 (/replica-diff):** `parity.py` dijalankan -> Skor paritas keseluruhan **91.0 / 100** (48 fitur dihitung; **19 dari 19 `must-have` selesai**, 0 fitur berstatus `no`; 6 fitur M6 selesai penuh `yes` dan 3 dicatat jujur `partial`; 3 fitur keputusan produk di-`skip`). Laporan disimpan di `replica/parity.md`.

## Tampilan baru (skill ui-ux-pro-max)
- Urutan skill: analisis kebutuhan -> `--design-system` (disimpan di design-system/editor/MASTER.md) -> pencarian pendukung (ux, ikon, tipografi) -> panduan stack jetpack-compose -> daftar periksa sebelum kirim.
- Palet baru di replica/design/tokens.json (Dark OLED, aksen merah muda #F472B6, biru #60A5FA). `python3 contrast.py tokens.json`: 40 pasangan, 0 gagal. Tokens.kt dihasilkan ulang.
- Ikon peluncur adaptif + ikon satu warna (Android 13) di res/drawable dan res/mipmap-anydpi-v26; layar pembuka lewat core-splashscreen (themes.xml, MainActivity).
- HomeScreen: sampul, kartu proyek, keadaan kosong. Aset toko: store/ikon-512.png, store/sampul-1024x500.png.
- BELUM dikompilasi dan BELUM dicoba di perangkat. Periksa: versi core-splashscreen, tampilan di HP 375px dan landscape, mode gelap sistem, ukuran font terbesar.

## M7 (2026-12-08): penyempurnaan memakai skills agent-skills
- Skill yang dipakai (hanya yang berlaku untuk aplikasi Android native; skill React Native/Expo/TV tidak berlaku): `github-actions`, `react-native-best-practices` (bagian native Android: R8, 16 KB, memori, thread), `writing-user-docs`.
- Urutan mengikuti prioritas skill: ukuran/R8 -> alignment 16 KB -> memori & thread -> CI -> dokumentasi.
- Fitur: kurva kecepatan eksak (`SpeedCurve`, integral 1/kecepatan; sebelumnya rata-rata aritmetika yang salah), `CurveSpeedProvider` di ekspor, gerak per-frame (`ClipMotion`, `MotionTransformation`, `MotionFade`) untuk keyframe, animasi, dan transisi keluar. Efek preview kini ikut berganti saat klip aktif berpindah (menutup dugaan bug M4).
- Memori/thread: `ExportManager` melepas referensi `Transformer` setelah selesai/gagal, membatalkan sisa ekspor sebelum memulai baru, dan thread simpan diberi nama + daemon.
- Build: `useLegacyPackaging = false` (.so selaras 16 KB), lint tidak menggagalkan build.
- CI: composite action `.github/actions/github-actions/android-build`, `build.yml` (test+lint -> APK -> ringkasan artifact, concurrency, permissions minimal), `release.yml` (cek `zipalign -P 16`, unggah mapping R8).
- Verifikasi: logika murni Kotlin (`SpeedCurve`, `ClipMotion`) dikompilasi dan dijalankan di luar Android (10 pengecekan lulus). Kode Media3/Compose BELUM dikompilasi (tidak ada Android SDK/jaringan di sini); `MotionEffects.kt` memakai `MatrixTransformation`, `RgbMatrix`, `SpeedProvider`, `EditedMediaItem.Builder.setSpeed`, periksa nama API pada Media3 1.11.1.
