# Bugs

Belum ada bug TERKONFIRMASI: aplikasi belum dijalankan. Per aturan replica-test, hanya yang direproduksi dilaporkan.

## To check (dugaan dari membaca kode, belum direproduksi)
- Build: versi KSP/Media3/AGP bisa tidak cocok; error kompilasi diharapkan di putaran pertama.
- Ekspor: Transformer dengan beberapa klip beda resolusi/rotasi; ekspor tanpa jalur audio.
- Timeline: loop gulir <-> seek bisa berkedip saat jeda; skala 80dp/dtk membuat klip 100 ms hanya 8dp.
- Room: URI Photo Picker mungkin tak bisa dibaca lagi setelah app ditutup (Spike A).
- Ekspor kedua kali: Transformer lama mungkin belum dilepas.
- Tak ada foreground service: ekspor panjang bisa mati di latar.

## To check M3 (dugaan dari membaca kode, belum direproduksi)
- Ekspor dengan `TextOverlay` + `StaticOverlaySettings` dan `GainAudioProcessor`: perlu diverifikasi pada versi Media3 stabil terbaru di Android Studio (API `StaticOverlaySettings` vs `OverlaySettings` bisa berbeda tergantung versi Media3).
- Pemutar audio sekunder di `EditorScreen`: saat ini hanya memutar item audio pertama di track audio pada preview (multi-audio bersamaan baru digabung di `ExportManager`).
- `EditedMediaItemSequence.Builder` untuk audio di `ExportManager`: belum menyisipkan `Gap` jika `audioItem.startMs > 0` (audio mulai dari awal saat ekspor; perlu `addGap` sesuai versi Media3).
- Migrasi Room v1 -> v2 (`MIGRATION_1_2`): belum dijalankan di perangkat/Robolectric, wajib diuji dengan proyek M2 yang sudah ada.

## To check M4 (dugaan dari membaca kode, belum direproduksi)
- `ExoPlayer.setVideoEffects(mapped)` saat klip berganti di tengah playlist: saat ini efek di-set berdasarkan `activeClip` ketika `LaunchedEffect(mainClips, effects)` berjalan; jika dua klip berurutan punya filter berbeda, efek klip berikutnya perlu diperbarui saat `currentMediaItemIndex` berpindah.
- `SpeedChangeEffect` di `ExportManager`: perlu diverifikasi pada Media3 `1.5.1` (di beberapa versi Media3, `SpeedChangeEffect` butuh `EditedMediaItem.Builder` atau `AudioProcessor` Sonic untuk menjaga sinkronisasi audio).
- `StaticOverlaySettings.Builder().setRotationDegrees(...)`: cek apakah metode ini tersedia di versi Media3 yang Anda pakai.
- Efek `blur`, `pixelate`, `shake`, `reverse`, `transisi`, dan `animasi` baru berupa kerangka/versi ringan (belum shader GLSL penuh / pra-render mundur).

## To check M5 (dugaan dari membaca kode, belum direproduksi)
- `WhisperNative` memerlukan proyek C++/CMake (`whisper.cpp` MIT) untuk menghasilkan `libwhisper_jni.so` (ABI `arm64-v8a`); tanpa `.so` tersebut, `CaptionPipeline` akan mengembalikan pesan bahwa library native belum dikompilasi.
- `TypefaceSpan(Typeface)` di `ExportManager`: `TypefaceSpan(Typeface)` memerlukan Android API 28+ (`minSdk` proyek adalah 29, jadi aman, namun perlu diuji pada perangkat nyata).
- `EncoderCapabilities.querySupported()` pada sebagian HP melaporkan dukungan `3840x2160` di `MediaCodecList`, tetapi encoding 4K tetap bisa gagal bila memori GPU/RAM penuh saat `Transformer` berjalan.
- `KeyframeEvaluator` belum dihubungkan untuk menggerakkan properti per-frame di dalam `ExportManager`.

## To check M6 (dugaan dari membaca kode, belum direproduksi)
- `ChromaKeyShaderProgram` pada Media3 `1.5.1`: perlu diverifikasi di perangkat apakah `GlProgram` menerima `#version 100` dengan `aFramePosition` pada versi Media3 yang digunakan.
- `MlKitPersonSegmenter` menggunakan API beta (`16.0.0-beta6`): penggabungan masker ke frame video Media3 secara real-time belum dihubungkan ke pipeline OpenGL.
- `Composition.Builder(sequences).setHdrMode(...)`: pastikan perangkat mendukung 10-bit HEVC saat memilih HDR; jika encoder menolak, fallback SDR diperlukan.

## To check M7 (dugaan dari membaca kode, belum direproduksi)
- `MotionTransformation`/`MotionFade`: pastikan waktu presentasi di ExoPlayer preview dan Transformer sama-sama dimulai dari 0 per klip (ada `ClippingConfiguration`).
- `RgbMatrix` hanya mengubah RGB; opasitas dirender sebagai pudar ke hitam, bukan transparan.
- `CurveSpeedProvider`: 24 segmen tetap; periksa audio tetap sinkron pada kurva ekstrem (4x ke 0,3x).
- Reverse, komposisi overlay di ekspor, dan transisi tumpang-tindih tetap belum ada.
