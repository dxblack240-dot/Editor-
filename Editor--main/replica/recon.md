# Recon map: CapCut (Android)

Scope: editor video di aplikasi Android: timeline, potong/gabung klip, teks, musik/audio, efek, ekspor.
Di luar slice: AI generatif, template TikTok, kolaborasi tim, akun/komunitas.
For: (belum ditentukan; asumsi sementara = produk sendiri untuk kreator pemula/menengah, perlu konfirmasi)
Date: 2026-12-07

## Batasan recon ini (baca dulu)

- **Hanya sumber publik berbentuk teks.** Tidak ada login, akun, APK, dekompilasi, atau pemantauan jaringan.
- **Belum ada screenshot.** Layar di bawah disusun dari teks pusat bantuan, listing, dan artikel. Kolom *states* berisi **dugaan**, bukan yang terlihat langsung. Untuk akurasi UI, ambil screenshot dari perangkat Anda sendiri (lihat `screens/README.md`).
- **Halaman Play Store tidak terbaca langsung.** Data Play (rating, "What's new", versi Android) berasal dari situs cermin; anggap confidence medium.
- **Banyak detail fitur berasal dari listing App Store iOS.** Aplikasinya sama, tetapi paritas di Android belum dikonfirmasi; ditandai di catatan.
- Sumber 4 bertanggal Februari 2025. Fitur dan harga CapCut sering berubah per wilayah, platform, dan toko.

## Sources

| # | source | URL | notes |
| --- | --- | --- | --- |
| 1 | Pusat bantuan: Standard vs Pro | https://www.capcut.com/help/capcut-standard-vs-pro | Dibaca penuh (2 Apr 2026). Isi paket, penyimpanan, AI. |
| 2 | Pusat bantuan: perubahan harga | https://www.capcut.com/help/pricing-change | Hanya cuplikan (25 Mar 2026). |
| 3 | Halaman harga | https://capcut.com/pricing | Hanya cuplikan: uji coba 7 hari; fitur berbeda per wilayah/platform. |
| 4 | TikTok Business Help: About CapCut | https://ads.tiktok.com/help/article/about-capcut?lang=en | Dibaca penuh. **Sumber terbaik**: tabel ketersediaan fitur Mobile/Web/PC + langkah per fitur. Feb 2025. |
| 5 | Listing App Store (iOS) | https://apps.apple.com/my/app/id1500855883 | Cuplikan. Daftar fitur lanjutan (keyframe, speed curve, 4K 60fps). Bukan Android. |
| 6 | Listing Play Store via cermin | https://techdevnotes.com/apps/android/capcut-video-editor/com.lemon.lvoverseas | Package `com.lemon.lvoverseas`; "What's new" 18 Nov 2026; ±13,2 juta rating. |
| 7 | Katalog Play via cermin | https://grand-screen.com/apps/capcut-video-editor/ | Android 5.0+; rating 3,4 (angka berbeda dengan sumber lain; tidak konsisten). |
| 8 | Pusat bantuan: Editing & Exporting | https://www.capcut.com/help/editing-and-exporting | Hanya indeks/cuplikan: trimming, transisi, efek, audio, color tools, ekspor macet 99%, watermark. |
| 9 | Panduan AI video editor | https://www.capcut.com/resource/ai-video-editor-guide | Auto Cut, auto captions, timeline multi-track. |
| 10 | 9to5Google: CapCut Pad | https://9to5google.com/?p=716132 | Versi tablet: timeline lebih presisi, chroma key, stabilisasi. |
| 11 | BIGVU: harga & Free vs Pro (pihak ketiga) | https://bigvu.tv/blog/capcut-pricing-2026-free-vs-pro-whats-included-alternatives/ | Harga web AS dan isi Pro; mengutip halaman CapCut per 3 Nov 2026. Laporan pengguna "extract audio kini Pro". |
| 12 | Tutorial pemula | https://www.capcut.com/resource/capcut-tutorial-for-beginners | Alur dasar: unggah, trim/split, ekspor. |
| 13 | Walkthrough mobile (highlight) | https://www.capcut.com/create/capcut-mobile-video-editing-match-highlights | Teks, speed, freeze, object tracking, transisi; opsi ekspor. |

## Core loop

Pengguna mengimpor klip dari galeri, memotong dan menyusunnya di timeline, menambah teks/musik/efek, lalu mengekspor video siap unggah ke media sosial; yang membuat mereka membayar adalah aset premium, kredit AI, dan ekspor tanpa batasan (Pro).

## Screens

Kolom *states* = **diduga**, belum dilihat langsung.

| ID | screen | route / how to reach | purpose | key components | states (diduga) |
| --- | --- | --- | --- | --- | --- |
| S01 | Beranda | Buka app | Mulai proyek, buka draft | Tombol + (New project), daftar proyek, tab template | kosong (belum ada proyek), terisi, memuat |
| S02 | Pemilih media | S01 > + | Pilih video/foto dari galeri | Grid galeri, album, pilih multi, tombol Add/Import | izin ditolak, kosong, terpilih n |
| S03 | **Editor utama** | S02 > Add | Preview + timeline + toolbar bawah | Preview canvas, play/pause, timeline multi-track, playhead, toolbar bawah scrollable, Undo/Redo, tombol Export, tombol rasio | proyek kosong, terisi, memutar, memuat, error decode |
| S04 | Toolbar klip terpilih | S03 > tap klip | Alat khusus klip | Split, Speed, Animation, Cutout, Volume, Delete, dll. | tak ada klip dipilih, klip video, klip foto |
| S05 | Panel kecepatan | S04 > Kecepatan | Ubah kecepatan konstan (0.1x–100x), kurva kecepatan (preset & titik kustom 0.1x–10x), serta aksi Freeze & Reverse | Tab Normal / Kurva, slider 0.1x–100x, editor grafik kurva, tombol Freeze & Reverse | default, diubah, klip foto (diduga nonaktif untuk reverse), memproses reverse, layar sempit |
| S06 | Panel teks | Toolbar > Teks (S03) | Tambah item teks baru atau pilih/edit teks di track teks | Tombol Tambah teks (+), daftar/indikator teks di playhead, pintasan ke S07 (Template & Auto Captions ditunda ke M4/M5) | kosong (belum ada teks), terisi, memuat, error, layar sempit |
| S07 | Editor gaya teks | S06 > + / tap item teks | Atur isi, gaya dasar (font, warna, ukuran), posisi gestur, dan durasi | Input teks, pemilih font bawaan, pemilih warna (swatch), slider ukuran, slider/kontrol posisi & durasi, tombol Selesai/Hapus | kosong (validasi tak boleh kosong), fokus keyboard, memilih font/warna, teks panjang (bungkus multi-baris), memuat, error, layar sempit |
| S08 | Dialog auto captions | S06 > Teks otomatis | Hasilkan teks dari ucapan di perangkat (Whisper on-device, arm64-v8a) | Pilih bahasa, pilih model (Base Multibahasa / Base Indonesia), dialog unduh model (progres, resume, cek ukuran/integritas), progres per bagian, tombol Batal | bukan arm64-v8a, model belum diunduh, unduhan gagal/offline, memproses, tak ada ucapan, dibatalkan, layar sempit |
| S09 | Panel audio | Toolbar > Audio (S03) | Impor audio lokal (SAF), ekstrak audio dari klip video terpilih, atur volume | Tab Musik lokal / Ekstrak audio (Voiceover di M5; katalog musik = skip), daftar item audio, slider volume per klip & per item audio, tombol Hapus | kosong (belum ada audio), terisi, memuat (mengimpor/mengekstrak), error (file tak terbaca / video tanpa audio), izin ditolak, layar sempit |
| S10 | Pemilih musik | S09 > Music | Telusuri dan tambah musik | Daftar lagu, pratinjau, tombol + | memuat, offline, terkunci Pro |
| S11 | Perekam voiceover | S09 > Voiceover | Rekam narasi mikrofon jadi item audio di timeline | Tombol rekam/stop/simpan, indikator level mikrofon (meter), penghitung durasi | siap, merekam, izin mikrofon ditolak, ruang penyimpanan kurang, error perangkat audio, layar sempit |
| S12 | Panel text-to-speech | S06/S07 > Ubah ke suara (TTS) | Hasilkan audio narasi dari teks memakai mesin TTS bawaan Android | Pilih teks, daftar suara/bahasa Android TTS, tombol Pratinjau & Terapkan | tak ada teks, TTS tidak tersedia/bahasa belum terpasang, memproses, gagal, layar sempit |
| S13 | Panel efek | Toolbar > Efek | Tambah efek visual buatan sendiri pada klip terpilih | Grid efek (minimal 8 preset orisinal), slider intensitas (diduga), tombol Hapus/Terapkan | kosong (tak ada klip dipilih), terisi, memuat, error, layar sempit |
| S14 | Panel filter & adjust | Toolbar > Filter / Adjust | Pilih filter warna (min 10 preset) & atur kecerahan, kontras, saturasi, eksposur, suhu, ketajaman | Tab Filter / Adjust, grid filter, slider intensitas & parameter warna, tombol Reset | kosong (tak ada klip), default, diubah, layar sempit |
| S15 | Picker transisi | Ketuk titik sambung antar dua klip di timeline | Tambah transisi antar klip (min 8 preset) + durasi | Grid transisi (Fade, Slide, Zoom, Wipe, dll.), slider durasi (0.1s–2.0s, diduga), tombol Terapkan/Hapus | hanya satu klip (nonaktif), klip terlalu pendek dari durasi transisi, terisi, layar sempit |
| S16 | Picker animasi klip | S04 > Animasi | Animasi masuk, keluar, dan kombinasi pada klip/overlay | Tab Masuk / Keluar / Kombinasi, grid animasi orisinal, slider durasi | kosong (tak ada klip), default, durasi melebihi klip (diduga dibatasi otomatis), layar sempit |
| S17 | Format/rasio aspek | Toolbar > Format | Ubah rasio | Daftar rasio (9:16, 16:9, 1:1, dll.) | default |
| S18 | Panel font & keyframe | S07 > Impor font / S03 > Keyframe | Impor font lokal (.ttf/.otf) untuk teks & atur keyframe animasi (posisi, skala, rotasi, opasitas, volume) | Pemilih file font (.ttf/.otf), daftar font lokal, tombol tambah/hapus keyframe, pemilih interpolasi (Linear/Ease) | font rusak/tak terbaca, tak ada keyframe, item tak dipilih, layar sempit |
| S19 | Pengaturan ekspor | S03 > Export | Pilih resolusi/fps | Resolusi, frame rate, (bitrate), tombol Export | default, opsi terkunci Pro |
| S20 | Progres dan hasil ekspor | S19 > Export | Menunggu lalu bagikan | Progres, jangan keluar app, tombol Done/Share | merender, selesai, gagal (mis. macet 99%) |
| S21 | Paywall Pro | Aset/opsi terkunci | Upsell langganan | Daftar paket bulanan/tahunan, uji coba 7 hari, tombol berlangganan | memuat harga, gagal tagih |

## Flows

```
F01 Core loop: dari nol sampai video jadi
    S01 -> S02 -> S03 -> (edit) -> S19 -> S20
    happy path clicks: ±5 minimum (New project, pilih klip, Add, Export, Export). Estimasi dari teks bantuan.
    edge: izin galeri ditolak, memori penuh, ekspor macet 99%, aplikasi ditutup saat ekspor

F02 Potong dan gabung klip
    S03 -> tap klip (S04) -> geser playhead -> Split -> seret ujung untuk trim -> seret klip untuk urutan
    happy path clicks: ±3 untuk satu pemotongan (pilih klip, posisikan playhead, Split)
    edge: split di titik awal/akhir klip, klip pendek, klip foto, subtitle tak bisa di-split

F03 Tambah, edit gaya, posisi gestur, dan durasi teks (M3; auto captions di M5)
    S03 -> S06 (Panel teks) -> S07 (isi teks, pilih font/warna/ukuran) -> seret posisi di preview canvas -> atur durasi & geser di track teks S03
    happy path clicks: ±3 untuk menambah teks manual dan mulai mengedit
    edge: teks kosong/spasi saja, teks panjang keluar bingkai atau terpotong di layar sempit, durasi teks melebihi total durasi video, ubah gaya saat memutar, tap di luar teks untuk batal pilih

F04 Impor audio lokal, ekstrak audio dari video, dan atur volume (M3; voiceover S11 di M5)
    S03 -> S09 -> Impor audio lokal (SAF) -> muncul di track audio S03  |  S03 -> pilih klip video -> S09 (Ekstrak audio) -> muncul di track audio  |  pilih klip/item audio -> ubah volume (0%–200%)
    happy path clicks: ±3 untuk impor audio lokal atau ekstrak audio
    edge: file audio rusak/format tak didukung, video sumber tidak punya trek audio, durasi audio lebih panjang/pendek dari timeline video, izin baca file dicabut setelah app ditutup, layar sempit pada kontrol volume

F05 Efek, filter, adjust, transisi, animasi, overlay & stiker (M4)
    S03 -> S04/Toolbar -> S05 (kecepatan/freeze/reverse) | S13 (efek) | S14 (filter/adjust) | S15 (transisi antar klip) | S16 (animasi) | Overlay & Stiker (gestur di preview)
    happy path clicks: ±3 per penyesuaian
    edge: klip foto vs video (reverse/audio), durasi transisi > durasi klip, freeze di ujung klip, overlay melewati durasi utama, layar sempit

F06 Ekspor dan bagikan
    S03 -> S19 -> S20 -> Share
    happy path clicks: ±3 setelah editing
    edge: watermark pada ekspor gratis (tergantung fitur yang dipakai), ruang penyimpanan, gagal render

F07 Menemui paywall
    Aset/opsi terkunci -> S21 -> uji coba 7 hari / berlangganan / tutup
    edge: harga berbeda per wilayah/toko; paket berbeda nama per toko
```

## Components

| component | variants | states | used on |
| --- | --- | --- | --- |
| Toolbar bawah scrollable | level utama, level klip | default, aktif, terkunci | S03, S04 |
| Timeline multi-track | track video utama, overlay, teks, audio | scrub, zoom (pinch), seleksi, drag | S03 |
| Playhead (garis putih) | - | diam, digeser | S03 |
| Handle trim klip | kiri, kanan | default, ditarik | S03 |
| Preview canvas dengan gestur | - | transformasi (geser/skala/putar) teks dan klip | S03, S07 |
| Bottom sheet panel | teks, audio, efek, filter, transisi | terbuka, tertutup | S05-S18 |
| Grid aset dengan tombol + | efek, transisi, stiker, template teks | normal, terpilih, terkunci Pro, memuat | S06, S13, S15, S16 |
| Slider | kecepatan, volume, intensitas | default, ditarik, nilai | S05, S14 |
| Tab segmen | New Text / Template / Auto Captions; Music / Sounds / Extract / Voiceover | aktif, tidak aktif | S06, S09 |
| Badge Pro | - | terlihat pada aset berbayar | S10, S13, S15, S19 |
| Dialog progres | auto captions, ekspor | berjalan, selesai, gagal | S08, S20 |
| Tombol primer (Export) | - | default, tertekan, nonaktif | S03, S19 |
| Picker izin | galeri, mikrofon | diminta, ditolak | S02, S11 |

## Inferred data model

```
Project      id, name, aspect_ratio, canvas_size, fps, created_at, updated_at, cover_ref
             evidence: S01 daftar proyek, S17 rasio
             confidence: medium (draft tidak dijelaskan eksplisit)

Track        id, project_id, type (video | overlay | text | audio | effect), order
             evidence: "multitrack" [4], S03
             confidence: medium

Clip         id, track_id, media_id, start_on_timeline, source_in, source_out,
             speed, speed_curve, volume, transform (x, y, scale, rotation), animation_in, animation_out
             evidence: split/trim/speed [4][5], S04-S05
             confidence: high untuk split/trim/speed; guess untuk struktur transform

MediaAsset   id, uri, type (video | image | audio), duration, width, height
             evidence: S02 impor galeri
             confidence: high

TextItem     id, track_id, content, font, color, size, start, duration, style_preset_id,
             animation, source (manual | auto_caption | tts)
             evidence: S06-S08, [4]
             confidence: high

Caption job  id, project_id, language, status, result_text_item_ids
             evidence: S08 [4]
             confidence: medium

AudioItem    id, track_id, source (local | library | extracted | voiceover | tts),
             volume, fade_in, fade_out, start, duration
             evidence: S09-S12 [4][5]
             confidence: medium (fade = guess)

Effect       id, target (clip | project), preset_id, params, start, duration
             evidence: S13-S14 [4]
             confidence: medium

Transition   id, between_clip_a, between_clip_b, preset_id, duration
             evidence: S15 [4]
             confidence: medium

Keyframe     id, clip_id, property, time, value, easing
             evidence: listing "keyframe untuk semua setelan" [5]
             confidence: medium (struktur = guess)

ExportJob    id, project_id, resolution, fps, bitrate?, format (mp4), status, output_uri, watermark
             evidence: S19-S20 [4][5][13]
             confidence: medium

Entitlement  user_id?, plan (free | pro), source (play_billing), trial_ends_at
             evidence: S21 [1][3]
             confidence: guess (paywall di sisi klien/akun tidak terlihat)
```

Relationships: Project 1-n Track, Track 1-n Clip/TextItem/AudioItem/Effect, Clip n-1 MediaAsset, Clip 1-n Keyframe, Transition menghubungkan dua Clip berurutan, Project 1-n ExportJob.

## Feature matrix

See `features.csv` (58 baris). Must: 19, should: 21, could: 11, skip: 7.

## Out of scope (cannot or should not be cloned)

- **Katalog musik dan efek suara berlisensi** (jutaan klip). Hak cipta dan kontrak label. Klon hanya impor file lokal; konten sendiri harus berlisensi.
- **Pustaka aset bawaan CapCut**: efek, filter, stiker, font, template teks. Milik atau berlisensi ke CapCut. Buat set orisinal sendiri yang kecil.
- **Pustaka template tren TikTok (6k+)** dan template bisnis: konten dan jaringan TikTok.
- **AI generatif** (Seedance, Sora 2, Seedream, dll.), **avatar AI**, **custom voice**: model dan suara milik mitra/berlisensi.
- **Integrasi TikTok / Ads Manager / Google Photos**: kesepakatan mitra.
- **Teamspace, kolaborasi, brand library**: di luar slice editor.
- **Bisa ditiru tetapi mahal atau berisiko**: auto captions (butuh mesin speech-to-text dan dukungan bahasa), cutout/hapus latar (model segmentasi), stabilisasi, text-to-speech (butuh suara berlisensi), langganan (aturan Play Billing).
- **Jangan meniru tampilan persisnya**: tata letak dan alur boleh dipelajari; ikon, nama fitur khas, dan gaya visual adalah trade dress CapCut. Itu urusan `replica-design` dan `replica-brand`.

## Size

Screens 21, flows 7, entities 11. Hard parts:

1. **Mesin render/preview dan ekspor** (pemutaran multi-track real-time, kodek, efek, ekspor stabil di ragam perangkat Android; ada keluhan ekspor macet 99% pada produk asli).
2. **UI timeline multi-track** (gestur: pinch zoom, drag, trim, snapping; performa di perangkat murah).
3. **Fitur AI** (auto captions, cutout) dan **aset berlisensi** (musik/efek) yang tidak bisa disalin.

Size: **M** untuk 19 fitur must saja (editor dasar yang bisa ekspor); **L** untuk seluruh slice dengan fitur should/could. Tidak ada janji klon yang sempurna.

## Pembaruan Recon M6 (Fitur Lanjutan On-Device, 2026-12-07)

Catatan: seluruh fitur M6 dirancang 100% gratis dan on-device (tanpa paywall, tanpa cloud, tanpa watermark).

| ID | screen | route / how to reach | purpose | key components | states (diduga) |
| --- | --- | --- | --- | --- | --- |
| S22 | Panel Cutout & Chroma Key | S04 > Cutout / Chroma | Hapus latar orang (ML Kit) atau warna latar (shader GLSL) | Tombol aktifkan cutout orang, pemilih warna chroma, slider toleransi & kehalusan tepi | nonaktif, memuat model, aktif, bukan orang/hasil kurang rapi, layar sempit |
| S23 | Panel Stabilisasi & Slow-Mo | S04 > Stabilisasi / Kecepatan | Haluskan guncangan kamera & frame blending | Tombol stabilisasi, slider kekuatan, peringatan klip panjang (>30 dtk), toggle frame blending | nonaktif, memproses, klip terlalu panjang, selesai, layar sempit |
| S24 | Panel Noise Reduction | S04 / S09 > Reduksi Bising | Kurangi bising latar audio & bandingkan sebelum/sesudah | Toggle aktif, slider ambang bising, tombol Bandingkan (Sebelum/Sesudah) | klip foto (nonaktif), sebelum, sesudah, layar sempit |
| S25 | Panel Auto Cut | S03 > Auto Cut | Deteksi jeda ucapan (energi audio) atau ketukan musik (onset beat) | Tab Jeda Ucapan / Ikuti Ketukan, slider ambang, daftar usulan potongan, tombol Terapkan / Batalkan | tak ada audio, memproses, tak ada jeda/ketukan, usulan siap, layar sempit |
| S26 | Panel Object Tracking | S03 > Pelacakan Objek | Lacak objek di video agar teks/stiker mengikuti | Pemilih target teks/stiker, tombol Mulai Lacak, indikator batas akurasi | tak ada objek terdeteksi, melacak, selesai, layar sempit |
| S27 | Pemilih Template Video | S01 / S03 > Template | Pakai ulang struktur klip/teks/efek buatan sendiri (mesin template) | Daftar 3 template contoh buatan sendiri, tombol Pakai Template & Simpan sebagai Template | kosong, terisi, slot belum lengkap, layar sempit |

```
F08 Alur Fitur Lanjutan M6 (On-Device)
    S04 -> S22 (Cutout / Chroma) | S23 (Stabilisasi / Frame Blend) | S24 (Reduksi Bising + Bandingkan)
    S03 -> S25 (Auto Cut: Jeda / Beat -> Terima / Batal) | S26 (Pelacakan Objek -> Stiker/Teks ikut)
    S01/S03 -> S27 (Template berslot -> isi klip -> Ekspor S19/S20 HDR atau fallback SDR)
```
