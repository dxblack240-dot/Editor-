# Architecture: Editor video Android sederhana (rebuild fitur inti CapCut Android)

Dasar: `replica/recon.md` dan `replica/features.csv` (58 fitur: 19 must, 21 should, 11 could, 7 skip).
Pembangun: pemula. Target: aplikasi Android sederhana yang bisa mengimpor, memotong, memberi teks/musik, lalu mengekspor video.
Tanggal: 2026-12-07

## Keputusan terbesar: tidak ada backend

Editor video bekerja di HP: memutar, memotong, dan merender video terjadi di perangkat. Semua fitur must dan sebagian besar should tidak butuh server. Akibatnya:

- Tidak ada web app, login, email, atau hosting untuk versi 1. Itu menghapus separuh pekerjaan stack bawaan skill.
- Data proyek disimpan lokal (SQLite lewat Room). Privasi sederhana: video tidak meninggalkan HP.
- Server baru dipertimbangkan jika Anda menambah sinkronisasi cloud, kolaborasi, atau AI di server. Semuanya fase `could`.

## Stack

| layer | pilihan | kenapa |
| --- | --- | --- |
| bahasa | Kotlin | Bahasa resmi Android; semua contoh dan dokumentasi memakainya |
| UI | Jetpack Compose + Material 3 | UI deklaratif; satu Activity, tanpa XML. Cocok untuk timeline kustom |
| navigasi | Navigation Compose | Hanya 3 sampai 4 layar penuh; panel lain berupa bottom sheet |
| mobile framework | **Native Android** (bukan Expo/React Native) | Editor video butuh akses langsung ke codec dan GPU. Di React Native Anda tetap akan menulis modul Kotlin, jadi mulai langsung di Kotlin |
| preview | Media3 ExoPlayer | Pemutar standar Google; dukung klip dan efek. `CompositionPlayer` (preview komposisi) berstatus eksperimental sejak 1.9.0 |
| ekspor + efek | Media3 Transformer + modul effect | Pustaka Google untuk memotong, menggabung, kecepatan, overlay, ekspor MP4. Objek `Composition` yang sama dipakai untuk preview dan ekspor |
| thumbnail/metadata | Media3 inspector (`FrameExtractor`, `MetadataRetriever`) | Mengambil gambar mini untuk timeline tanpa memutar video |
| database | Room (SQLite) | Penyimpanan lokal standar Android; migrasi otomatis antar versi |
| state | ViewModel + StateFlow, model proyek immutable | Memudahkan undo/redo dan autosave |
| async | Kotlin Coroutines | Impor dan ekspor tidak boleh memblokir UI |
| pemilih media | Android Photo Picker | Tanpa dialog izin di awal; Google menganjurkannya untuk memilih media |
| bayar (nanti) | Google Play Billing | Hanya fase could; belum ada tabel karena status langganan disimpan Google |
| pekerjaan latar | Coroutine dulu; foreground service saat ekspor panjang | Ekspor video bisa lama; Android bisa mematikan proses di latar |
| hosting | Tidak ada | Distribusi lewat APK uji coba, lalu Google Play |

Versi: pakai Media3 stabil terbaru. Saat riset ini, versi yang saya temukan adalah **1.10.0 (rilis 25 Maret 2026)**; cek versi terbaru saat membuat proyek. Cek juga syarat `minSdk` Media3 dan target SDK yang diwajibkan Play. Saran awal: **minSdk 26 (Android 8.0)**, itu cukup luas dan menghindari banyak kasus lama.

Struktur kode (satu modul, tanpa microservice):

```
app/src/main/java/.../
  ui/       layar Compose (home, editor, timeline, panel, export)
  data/     Room: entity, dao, database; ProjectRepository
  domain/   model Project/Clip/TextItem (immutable); EditCommands; UndoStack
  media/    CompositionBuilder, PreviewController, ExportManager, MediaSaver
```

Prinsip inti: **model `Project` adalah satu-satunya sumber kebenaran.**
`Project` ──(`CompositionBuilder`)──► `Composition` ──► preview dan ekspor. Setiap edit membuat salinan baru `Project` (`copy`); undo/redo cukup menyimpan tumpukan salinan; autosave menulis ke Room dengan jeda ±1 detik.

## Schema

Tabel: 8 (file lengkap: `replica/schema.sql`, sudah diuji di SQLite: constraint menolak data tak valid dan hapus proyek menghapus semua anaknya).
Aturan akses: **tidak ada**. Satu perangkat = satu pemilik, data ada di penyimpanan privat aplikasi, jadi tidak ada `user_id` dan tidak ada RLS. Tambahkan `user_id` hanya jika nanti ada cloud sync.
Penyimpanan: waktu = epoch ms UTC; durasi = ms; id = UUID teks dibuat di Kotlin.

| tabel | isi | dari entitas recon |
| --- | --- | --- |
| `projects` | nama, rasio aspek, fps, cover | Project |
| `media_assets` | URI video/foto/audio, durasi, ukuran, rotasi, `is_missing` | MediaAsset |
| `clips` | klip main dan overlay: urutan, trim, speed, reverse, volume, transform | Clip + Track (jadi kolom `track_kind`) |
| `text_items` | teks manual, caption, penanda TTS: waktu, font, warna, posisi | TextItem + Caption job (jadi `source='caption'`) |
| `audio_items` | musik lokal, hasil ekstrak, voiceover, TTS: waktu, volume, fade | AudioItem |
| `clip_effects` | filter, efek, adjust, animasi masuk/keluar, transisi | Effect + Transition (jadi `kind='transition_out'`) |
| `keyframes` | keyframe per properti klip (fase lanjutan) | Keyframe |
| `export_jobs` | resolusi, fps, status, progres, URI hasil, salinan proyek | ExportJob |

Entitas **Entitlement** (langganan) tidak punya tabel: status ditanyakan ke Google Play Billing saat dibutuhkan.

Keputusan yang perlu Anda tahu:

- **File video tidak disalin.** Database hanya menyimpan alamat (URI) ke video di galeri. Kalau file dipindah/dihapus, `is_missing = 1` dan aplikasi meminta pilih ulang.
- **Cascade ke semua anak.** Menghapus proyek menghapus klip, teks, audio, efek, dan riwayat ekspor miliknya. File di galeri tidak tersentuh.
- **Urutan klip tidak memakai unique index.** Memindah klip berarti mengubah banyak baris sekaligus; unique index akan menolak keadaan sementara. Dijaga di kode, dalam satu transaksi, dengan tes unit.
- **Room tidak punya anotasi untuk CHECK dan partial index** (sepengetahuan saya). `schema.sql` adalah kontrak; aturannya ditegakkan di validasi repository dan tes. Room membuat tabel dari kelas `@Entity` Kotlin, jadi file `.sql` tidak dijalankan di aplikasi.
- **Aset efek, filter, stiker, font adalah milik Anda.** `preset_key` menunjuk preset buatan sendiri; set kecil dulu (lihat skip di recon).

## API

Tidak ada server, jadi tidak ada endpoint HTTP, webhook, atau cron. "API" aplikasi ini ada tiga lapis. Semua pemanggil adalah kode aplikasi Anda sendiri; tidak ada pengguna lain yang memanggilnya.

### 1. Rute navigasi

| route | layar | flow |
| --- | --- | --- |
| `home` | S01 | F01 |
| `editor/{projectId}` | S03 (panel S04–S18 sebagai bottom sheet) | F02–F05 |
| `export/{projectId}` | S19, S20 | F06 |
| `paywall` | S21 (fase could) | F07 |

### 2. Fungsi inti per flow (repository, perintah edit, manajer media)

| fungsi | melakukan apa | input | output | flow |
| --- | --- | --- | --- | --- |
| `ProjectRepository.create(uris)` | Buat proyek, aset, dan klip awal dari media terpilih | daftar URI | `projectId` | F01 |
| `ProjectRepository.observeAll()` | Daftar proyek, terbaru dulu | – | `Flow<List<ProjectSummary>>` | F01 |
| `ProjectRepository.load(id)` / `save(project)` | Baca dan autosave (jeda ±1 dtk, satu transaksi) | id / `Project` | `Project` | F01–F06 |
| `ProjectRepository.delete(id)` | Hapus proyek (cascade) | id | – | F01 |
| `MediaImporter.inspect(uri)` | Baca durasi, ukuran, rotasi, ada-audio; buat thumbnail | URI | `MediaAsset` | F01 |
| `EditCommands.split(p, clipId, atMs)` | Belah klip di playhead | proyek, id, waktu | `Project` baru | F02 |
| `EditCommands.trim(p, clipId, inMs, outMs)` | Ubah titik awal/akhir klip | … | `Project` baru | F02 |
| `EditCommands.delete(p, clipId)` | Hapus klip, rapatkan urutan | … | `Project` baru | F02 |
| `EditCommands.move(p, clipId, toPosition)` | Ubah urutan klip | … | `Project` baru | F02 |
| `EditCommands.setAspect(p, w, h)` | Ubah rasio kanvas | … | `Project` baru | F02 |
| `UndoStack.undo()` / `redo()` | Mundur/maju satu edit | – | `Project` | F02–F05 |
| `EditCommands.addText / updateText / setTextTiming` | Tambah dan atur teks | … | `Project` baru | F03 |
| `EditCommands.addAudio(p, uri, startMs)` | Tambah musik lokal | … | `Project` baru | F04 |
| `AudioExtractor.extract(clip)` | Ekstrak suara dari video jadi aset audio | klip | `MediaAsset` | F04 |
| `EditCommands.setVolume / setFade` | Atur volume dan fade | … | `Project` baru | F04 |
| `EditCommands.applyEffect(p, clipId, kind, preset)` | Pasang filter/efek/transisi/animasi | … | `Project` baru | F05 |
| `CompositionBuilder.build(p)` | Ubah `Project` jadi `Composition` Media3 | `Project` | `Composition` | F01–F06 |
| `PreviewController.prepare(p)` | Siapkan pemutar pratinjau | `Project` | pemutar | F01–F05 |
| `ExportManager.start(p, settings)` | Render ke MP4, lapor progres | `Project`, resolusi, fps | `Flow<ExportProgress>` | F06 |
| `ExportManager.cancel(jobId)` | Batalkan ekspor | id | – | F06 |
| `MediaSaver.saveToGallery(file)` | Simpan ke galeri (folder Movies) lewat MediaStore | file | URI hasil | F06 |
| `ShareHelper.share(uri)` | Buka share sheet Android | URI | – | F06 |

Total: 22 baris fungsi inti (beberapa baris menggabung dua fungsi), 4 rute (1 di antaranya fase could).

### 3. Integrasi sistem Android

| integrasi | dipakai untuk | izin / catatan |
| --- | --- | --- |
| Photo Picker | Pilih video/foto (F01) | Tanpa izin di awal |
| Picker dokumen (SAF) | Pilih audio lokal (F04) | Tanpa izin di awal |
| MediaStore (tulis) | Simpan hasil ekspor (F06) | Tanpa izin di Android modern |
| Share intent | Bagikan hasil (F06) | – |
| Mikrofon | Voiceover (fase should) | `RECORD_AUDIO`, minta saat dipakai |
| Notifikasi | Progres ekspor di latar | `POST_NOTIFICATIONS` di Android 13+ |
| Foreground service | Ekspor panjang tetap hidup | Verifikasi tipe layanan yang disyaratkan di dokumentasi Android untuk versi target Anda |

Webhooks in: tidak ada. Webhooks out: tidak ada.
Jobs: (1) ekspor, dijalankan `ExportManager`; (2) pembuatan thumbnail, coroutine dengan cache di disk; (3) pembersihan file sementara saat aplikasi dibuka.
Hanya API publik resmi (Android SDK, Media3). Tidak ada endpoint pribadi CapCut yang dipakai.

## The parts that bite

- **Preview dan hasil ekspor bisa berbeda.** `CompositionPlayer` (satu `Composition` untuk preview dan ekspor) masih eksperimental sejak 1.9.0; cek statusnya di versi yang Anda pakai. Cadangan: pratinjau pakai ExoPlayer dengan playlist dan teks digambar di atas video lewat Compose, lalu ekspor memakai Transformer. Kekurangannya, dua jalur render harus dijaga agar tampil sama. **Putuskan di Milestone 3 setelah mencoba.**
- **Akses file setelah aplikasi ditutup.** URI dari Photo Picker mungkin tidak bertahan sampai aplikasi dibuka lagi (belum saya pastikan). Uji di Milestone 0 (Spike A). Jika tidak bertahan: pilih ulang otomatis, atau salin file ke penyimpanan aplikasi, atau minta izin media. Cek juga kebijakan Google Play soal izin media sebelum rilis.
- **Ragam perangkat dan codec.** Video bisa HEVC, HDR, VFR, bermetadata rotasi, atau 4K. Tidak semua HP merender semuanya. Uji di HP sungguhan; emulator tidak bisa diandalkan untuk encoding. Pusat bantuan CapCut sendiri memuat kasus ekspor macet di 99%.
- **Ekspor memakan waktu, memori, baterai, dan penyimpanan.** Cek ruang kosong sebelum mulai, tampilkan progres, tangani gagal dan batal, tangkap error ke kode (`error_code`).
- **Ekspor sambil mengedit.** Ekspor memakai salinan proyek saat tombol ditekan (`project_snapshot_json`), jadi tidak ada balapan antara edit dan render.
- **Proses dimatikan sistem.** Autosave tiap perubahan (dengan jeda); buka kembali proyek dengan status terakhir.
- **Kinerja timeline.** Thumbnail dibuat di latar dan di-cache; hanya gambar yang terlihat yang digambar. Timeline memakai pola "playhead tetap di tengah, isi timeline bergeser": waktu = posisi gulir ÷ piksel per ms. Ini lebih mudah dibuat daripada menyeret playhead.
- **Satuan waktu.** Media3 memakai mikrodetik di sejumlah API; database memakai milidetik. Satu tempat konversi, jangan tersebar.
- **Lisensi.** Hanya font yang berlisensi bebas (mis. OFL) yang boleh dibundel; musik adalah file milik pengguna. Tampilkan peringatan hak cipta saat ekspor.
- **Time zone, idempotency, GDPR:** hampir tidak relevan. Waktu absolut UTC, hanya `created_at`. Tidak ada webhook. Tidak ada data meninggalkan perangkat; hapus proyek = hapus data. Tinjau ulang jika kelak menambah analitik atau cloud.
- **Fitur AI** (auto captions, cutout): riset terpisah sebelum Milestone 5. Opsi: model on-device atau layanan pihak ketiga dengan kunci Anda sendiri; bahasa dan akurasi menentukan pilihan.

## Build order

Persiapan alat: Android Studio, satu **HP Android sungguhan** (kabel USB atau debugging nirkabel), akun GitHub untuk menyimpan kode. Setiap milestone selesai ketika bisa dijalankan di HP.

**M0. Persiapan dan dua uji coba (spike).** Buat proyek "Empty Activity" Compose; jalankan di HP.
- Spike A: pilih video dengan Photo Picker, tutup aplikasi, buka lagi, apakah URI masih bisa dibaca?
- Spike B: Transformer memotong satu video dan menyimpannya ke galeri.
- Lulus bila keduanya berhasil. Hasil spike menentukan cara menyimpan media.

**M1. Vertical slice (jelek tapi utuh).** Satu video dari galeri → pratinjau → trim dengan dua slider → Export → muncul di galeri.
- Layar: S02 (picker), S03 (minimal: preview + 2 slider), S19–S20 (ekspor minimal).
- Tabel: tidak ada (data di memori). Rute: `home` (satu tombol), `editor`, `export`.
- Fitur: buat proyek dari galeri, preview, trim, ekspor MP4, simpan ke galeri.

**M2. Penyimpanan dan timeline.** Layar daftar proyek; timeline sungguhan; banyak klip.
- Layar: S01, S03 penuh, S04, S17.
- Tabel: `projects`, `media_assets`, `clips`. Rute: semua `ProjectRepository`, `EditCommands`, `UndoStack`.
- Fitur must: draft tersimpan, timeline multi-track (main dulu), playhead/scrub/zoom, trim dengan handle, split, hapus, urutan/gabung klip, undo/redo, rasio aspek.

**M3. Teks, audio, ekspor lengkap. (Selesai di sini = "v0.1": semua 19 fitur must.)**
- Layar: S06, S07, S09, S19, S20.
- Tabel: `text_items`, `audio_items`, `export_jobs`.
- Fitur must: teks + gaya dasar + durasi di timeline; musik lokal; ekstrak audio; volume; pilihan resolusi; progres ekspor; share.
- Keputusan wajib: `CompositionPlayer` atau jalur cadangan untuk preview.
- Jika terlalu berat, tiga must yang paling aman ditunda: undo/redo, rasio aspek, share.

**M4. Should, bagian A (visual).** Kecepatan (konstan, freeze, reverse; kurva menyusul), transisi, animasi klip, filter, adjust, efek (set kecil buatan sendiri), stiker, track overlay.
- Layar: S05, S13–S16. Tabel: `clip_effects`.

**M5. Should, bagian B.** Auto captions (setelah riset), voiceover, text-to-speech, keyframe, impor font, fade audio, ekspor 4K dan pilihan fps, kebijakan watermark.
- Layar: S08, S11, S12, S18. Tabel: `keyframes`.

**M6. Could.** Cutout, chroma key, stabilisasi, optical flow, noise reduction, Auto Cut, object tracking, HDR, paywall + Play Billing (S21), mesin template, cloud.

**M7. Rilis.** Uji di beberapa HP, ikon dan nama (`replica-brand`), kebijakan privasi, formulir Data Safety di Play Console, build rilis.

**Perbaikan dari `replica-entrepreneur`:** ditambahkan setelah skill itu dijalankan.

Urutan skill: `/replica-design` sebelum M2 (token warna, tipe huruf, komponen). M0 dan M1 boleh dikerjakan lebih dulu karena memang tidak perlu rapi.

## Ukuran jujur

Untuk pemula yang dibantu AI: M0–M1 beberapa hari sampai dua minggu; M2–M3 (menuju v0.1) biasanya beberapa minggu sampai beberapa bulan, tergantung waktu belajar. Ini perkiraan kasar, bukan janji. Timeline (M2) dan preview/ekspor (M3) adalah dua bagian yang paling sering memakan waktu.

## Keputusan Arsitektur M3 (2026-12-07)

### 1. Preview vs Ekspor
Diputuskan tetap memakai **dua jalur terkoordinasi** alih-alih `CompositionPlayer`:
- **Preview:** `ExoPlayer` (playlist video/foto) + pemutar `ExoPlayer` sekunder untuk `audio_items` (tersinkron dengan `position` global) + **Compose overlay** untuk `text_items` (mendukung gestur seret `posX`/`posY` secara langsung tanpa rebuild `Composition`).
- **Ekspor:** `Media3 Transformer` dengan `Composition` multi-sequence (video/foto + `OverlayEffect`/`TextOverlay` + sequence audio terpisah + `AudioProcessor` untuk volume per klip/item).
- **Alasan:** `CompositionPlayer` masih berstatus eksperimental di Media3 1.5.1–1.9.0+, sedangkan jalur ExoPlayer + Compose overlay memberi respons gestur instan dan stabilitas lebih terjamin di banyak perangkat Android.

### 2. Migrasi Room versi 1 -> versi 2 (`MIGRATION_1_2`)
- **Tanpa menghapus data lama:** `fallbackToDestructiveMigration()` **dilarang**.
- Tabel `clips` ditambah kolom `isImage INTEGER NOT NULL DEFAULT 0` dan `volume REAL NOT NULL DEFAULT 1.0`.
- Ditambah tabel `text_items` dan `audio_items` beserta indeks `idx_text_timeline` dan `idx_audio_project` sesuai kontrak `replica/schema.sql`.
- Untuk foto di M3, foto memakai `Clip` dengan `isImage = true`, `sourceDurationMs` default (mis. 30.000 ms batas maks) dan `sourceOutMs = 3000L` (durasi tampil default 3 detik, bisa di-trim hingga `MIN_CLIP_MS`).

### 3. Catatan Versi Library
- `media3`: saat ini tertulis `1.5.1` di `app/build.gradle.kts`. Disarankan cek versi stabil terbaru (mis. `1.5.1` atau `1.6.x`/`1.9.x`+) di Android Studio agar API `TextOverlay`, `OverlayEffect`, dan `setImageDurationMs` cocok.
- `ksp`: `2.0.21-1.0.28` harus selalu cocok dengan versi Kotlin (`2.0.21`).

## Keputusan Arsitektur M4: Efek, Preview vs Ekspor, & Migrasi v2 -> v3 (2026-12-07)

### 1. Satu Sumber Kebenaran Efek (`Project.effects` + `EffectSpecMapper`)
- Seluruh efek visual, filter warna, adjust warna, animasi klip, dan transisi disimpan dalam satu daftar immutable `Project.effects: List<ClipEffect>` (dan properti klip `speed`, `speedCurve`, `isReversed`, transformasi `overlay`, serta `Project.stickers`).
- Kelas **`EffectSpecMapper`** mengubah `Clip` + `List<ClipEffect>` menjadi daftar `androidx.media3.common.Effect` (`RgbMatrix` / `Contrast` / `HslAdjustment` / `ScaleAndRotateTransformation` / shader GLSL ringan buatan sendiri) yang **dipakai bersama oleh `ExoPlayer` (preview) dan `Transformer` (ekspor)**.

### 2. Keputusan Jalur Preview vs Ekspor
- Tetap memilih **ExoPlayer (`setVideoEffects`) + Compose overlay layer** untuk preview, dan **Media3 Transformer** untuk ekspor (bukan `CompositionPlayer`).
- **Jaminan kesamaan hasil:** Filter warna, adjust (kecerahan, kontras, saturasi, eksposur, suhu), dan efek berbasis `RgbMatrix`/`GlEffect` memakai `EffectSpecMapper` yang sama. Transformasi overlay & stiker memakai koordinat normalisasi `[0..1]` yang dipetakan ke `graphicsLayer` (preview) dan `StaticOverlaySettings` (ekspor).
- **Risiko & Performa HP Menengah:**
  1. `Blur` multi-pass dan `Sharpen` 9-tap berat di GPU HP menengah saat preview 1080p; versi ringan memakai shader 5-tap tunggal / `RgbMatrix` cepat.
  2. `Reverse` pada klip panjang (>30 detik) berat karena H.264/HEVC tidak dirancang untuk *decode* mundur; di preview memakai *seek* mundur atau ditandai saat ekspor.
  3. Transisi antar klip di `ExoPlayer` playlist belum semulus `Transformer` multi-sequence; preview mensimulasikan transisi lewat *alpha/scale* Compose di tepi sambungan klip.

### 3. Migrasi Room v2 -> v3 (`MIGRATION_2_3`)
- `AppDb` naik ke **versi 3** dengan `addMigrations(MIGRATION_1_2, MIGRATION_2_3)` (tanpa menghapus data M2/M3).
- Tabel `clips` ditambah kolom: `trackKind`, `timelineStartMs`, `speed`, `speedCurveJson`, `isReversed`, `posX`, `posY`, `scale`, `rotationDeg`, `opacity`.
- Ditambah tabel `clip_effects` (FK `clips.id` CASCADE) dan `sticker_items` (FK `projects.id` CASCADE).

## Keputusan Arsitektur M5: Whisper On-Device, Keyframe, & Migrasi v3 -> v4 (2026-12-07)

### 1. Pipeline Auto Captions (On-Device, `arm64-v8a` saja)
- **Cek ABI:** Hanya tampil jika `Build.SUPPORTED_ABIS.contains("arm64-v8a")`. Pada perangkat lain, fitur disembunyikan dengan pesan jelas.
- **Unduhan Model:** `WhisperModelManager` mengunduh model MIT ke `filesDir/whisper_models/` dengan dukungan `Range` (bisa dilanjutkan), progres persen, cek ruang kosong (min 200 MB), dan verifikasi ukuran/integritas. **Ini satu-satunya koneksi jaringan aplikasi; nol audio keluar dari HP** (dicatat untuk formulir Data Safety Google Play).
- **Pipeline Audio & Memori Video Panjang:**
  1. `AudioPcmConverter` mendekode trek audio klip via `MediaExtractor` + `MediaCodec` menjadi **PCM mono 16 kHz**.
  2. Audio dipecah per **potongan 30 detik** (`480.000` sampel float ≈ 1,9 MB per potongan) agar video panjang (mis. 30 menit) tidak kehabisan RAM (*OOM*).
  3. `WhisperNative` (JNI ke `whisper.cpp` MIT) memproses tiap potongan di `Dispatchers.Default` dengan jeda singkat (`50 ms`) antar potongan untuk meredam panas CPU HP menengah, sambil melaporkan progres per potongan dan mendukung pembatalan seketika.
  4. Segmen hasil digeser sesuai posisi klip di timeline menjadi `TextItem` (bisa diedit isi, waktu, digabung, atau dibelah).

### 2. Keyframe dalam Satu Daftar (`Project.keyframes`)
- Seluruh keyframe (`POS_X`, `POS_Y`, `SCALE`, `ROTATION`, `OPACITY`, `VOLUME`) disimpan dalam `Project.keyframes: List<Keyframe>` dengan `easing` (`LINEAR`, `EASE_IN`, `EASE_OUT`, `EASE_IN_OUT`).
- Fungsi murni **`KeyframeEvaluator.evaluate(...)`** dipakai di preview Compose (`graphicsLayer` & volume) dan diteruskan ke `ExportManager`.

### 3. Migrasi Room v3 -> v4 (`MIGRATION_3_4`)
- `AppDb` naik ke **versi 4** dengan `addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)` tanpa menghapus data lama.
- `projects` + `watermarkEnabled` (default `0` = mati), `text_items` + `templateKey`, `audio_items` + `fadeInMs`, `fadeOutMs`.
- Tabel baru: `keyframes` dan `user_fonts` (menyimpan `.ttf`/`.otf` yang disalin ke penyimpanan privat app).

## Keputusan Arsitektur M6: Pipeline Efek Berat, Anggaran Performa, & Migrasi v4 -> v5 (2026-12-07)

### 1. Satu Pipeline (`Project -> EffectSpecMapper / Composition -> Preview & Ekspor`)
- Seluruh efek M6 (Chroma Key GLSL, Cutout orang, Stabilisasi, Frame Blending, Noise Reduction, HDR) disimpan di `Project.effects` / `Clip` dan dipetakan lewat `EffectSpecMapper` + `ExportManager` agar preview dan ekspor memakai parameter yang sama.
- **Mode Preview Kualitas Ringan (`Project.lowQualityPreview`):** Pengguna dapat menyalakan mode ringan agar efek berat (Cutout, Chroma Key, Stabilisasi) memproses frame pada resolusi lebih rendah saat preview, sementara ekspor tetap memakai resolusi penuh.

### 2. Anggaran Performa per Efek (Target HP Menengah)
| Efek | Perkiraan Waktu/Frame | Memori Tambahan | Mitigasi |
| --- | --- | --- | --- |
| Chroma Key (GLSL) | 2–4 ms (720p) | ~10 MB VRAM | Shader 1-pass `BaseGlShaderProgram` |
| Cutout Orang (ML Kit `STREAM_MODE`) | 25–65 ms | ~35 MB RAM | Mode `STREAM_MODE` di preview; `SINGLE_IMAGE_MODE` di ekspor; dibungkus antarmuka `PersonSegmenter` |
| Noise Reduction (Spectral Gate Kotlin) | <1 ms / buffer | ~1 MB RAM | DSP murni tanpa NDK |
| Auto Cut (Energi & Onset Beat) | ~1–3 dtk / menit audio | ~5 MB RAM | Dijalankan di `Dispatchers.Default` |
| Object Tracking (ML Kit `STREAM_MODE`) | 20–40 ms | ~25 MB RAM | Menghasilkan `Keyframe` posisi `POS_X`/`POS_Y` |
| Stabilisasi & Frame Blend | 15–45 ms | ~40 MB RAM | Batas peringatan untuk klip >30 detik |

### 3. Migrasi Room v4 -> v5 (`MIGRATION_4_5`)
- `AppDb` naik ke **versi 5** dengan `addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)` tanpa menghapus data lama.
- `projects` + `lowQualityPreview`; `clips` + `noiseReductionEnabled`, `noiseThreshold`; tabel baru `video_templates` untuk mesin template berslot.
