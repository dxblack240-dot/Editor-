# Komponen: editor video Android (design system orisinal)

Dasar: `replica/recon.md` (daftar komponen, layar S01–S21), `tokens.json`, `architecture.md`.
Status: spesifikasi lengkap; 4 komponen sudah dibuat sebagai kode starter (`android/Components.kt`): **Button, ToolButton, ProBadge, SegmentedTabs**. Sisanya dibangun saat milestone yang memakainya.

## Batasan (jujur)

- **Recon belum punya screenshot**, jadi tidak ada warna, ukuran, atau jarak CapCut yang diukur atau ditiru. Yang dipakai dari recon hanya **pola UX**: layout editor (preview di atas, timeline di tengah, toolbar di bawah), panel berupa bottom sheet, grid aset dengan tombol +, playhead tetap di tengah. Pola seperti ini umum di aplikasi editor video dan tidak dimiliki siapa pun.
- Nilai warna, tipografi, jarak, dan ukuran di bawah adalah **keputusan orisinal** untuk aplikasi Anda. Aksen biru-ungu muda hanyalah placeholder netral; `replica-brand` menggantinya.
- **Kode Kotlin belum dikompilasi** (tidak ada Android SDK di sini). Anggap sebagai draf yang perlu dijalankan di Android Studio; jika ada error merah, kirim ke saya.
- `tokens.css` dan konfigurasi Tailwind **tidak dibuat**: aplikasi ini native Android (Compose). Token diterjemahkan ke `Tokens.kt` lewat `generate_android.py`.

## Aturan sistem

| topik | aturan |
| --- | --- |
| Tema | Gelap saja di v1. Alasan: area video perlu dikelilingi warna netral supaya warna video terbaca apa adanya |
| Kedalaman | Lewat tingkat surface: `bg` < `surface` < `surface-raised`. Bayangan hanya untuk sheet dan menu |
| Area sentuh | Minimal 48dp untuk semua kontrol, termasuk handle trim (tampak 16dp, area sentuh 48dp) |
| Warna bukan satu-satunya petunjuk | Terpilih = warna + latar/ketebalan; jenis track = warna + ikon + label; status Pro = lencana teks "PRO" |
| Kontras | WCAG 2.2 AA: teks 4,5:1; elemen UI dan cincin fokus 3:1. Laporan: `contrast-report.txt` (36 pasangan, 0 gagal) |
| Gerak | 120 ms (cepat), 200 ms (biasa), kurva `cubic-bezier(.2,.8,.2,1)`. Hormati pengaturan animasi sistem (kalau pengguna mematikan animasi, jangan animasikan) |
| Ikon | Material Icons (Apache 2.0) lewat `androidx.compose.material:material-icons-extended`. Nama ikon di bawah adalah kandidat; cek lewat autocomplete Android Studio. Ikon dan ilustrasi CapCut tidak dipakai |
| Font | v1: font sistem Android (tanpa pengaturan, tanpa isu lisensi). Nanti: font lisensi OFL (mis. Inter) lewat `replica-brand` |
| Tepi layar | Edge-to-edge; hormati inset status bar, navigasi, dan kamera (`WindowInsets`) |
| Aksesibilitas gestur | Setiap gestur seret punya alternatif satu ketukan (tombol geser ±1 frame, tombol pindah klip kiri/kanan) |
| Bahasa | Teks antarmuka Indonesia, disimpan di `strings.xml` supaya mudah dilokalkan. Semua teks ditulis baru (draf di bagian akhir) |

## Anatomi layar editor (S03)

```
[ Top bar 56dp          : kembali | nama proyek | Ekspor        ]
[ Preview (fleksibel, minimal 40% tinggi layar)                 ]
[ Transport 48dp        : putar/jeda | timecode | undo redo    ]
[ Timeline ±200dp       : penggaris 24 + video 56 + track lain 36 ]
[ Toolbar bawah 72dp    : item 64x72, bisa digulir horizontal  ]
```

Jarak: padding layar 16, antar kelompok 24, dalam kelompok 8, grid aset 8. Jika timeline bertambah track, timeline menggulir vertikal sendiri; preview tidak mengecil di bawah minimum.

## Spesifikasi per komponen

Format: varian / ukuran / state / token / aksesibilitas / dipakai di.

**Button** (kode: `AppButton`)
- varian: primary, secondary, ghost, danger. ukuran: sm 40, md 48, lg 56dp. icon opsional.
- state: default, pressed, focus-visible (cincin 2dp `accent`), disabled, loading (spinner + label tetap tampil).
- token: primary `accent`/`on-accent`; secondary garis `border-input`; danger `danger`/`on-danger`; radius `md`; font label `sm/600`.
- a11y: area sentuh ≥48dp; saat loading TalkBack mengumumkan "Sedang diproses"; label tidak berupa ikon saja.
- dipakai: S01, S02, S19, S20, S21.

**IconButton**
- ukuran visual 24dp, area sentuh 48dp. varian: default, aktif (`accent`), disabled.
- a11y: wajib `contentDescription` ("Putar", "Urungkan", "Ulangi", "Kembali"). Undo/redo menyebut apa yang diurungkan bila ada.
- ikon kandidat: PlayArrow, Pause, Undo, Redo, ArrowBack, Share, Add.
- dipakai: S03, S18, S20.

**Top bar**
- tinggi 56dp; kiri tombol kembali, tengah nama proyek (satu baris, terpotong …), kanan tombol Ekspor (Button primary sm).
- state: normal, nama panjang, menyimpan (indikator kecil "Tersimpan"). token: `surface`.
- dipakai: S03, S19.

**ToolButton + Toolbar bawah** (kode: `ToolButton`)
- dua tingkat: utama (Potong, Teks, Audio, Efek, Filter, Transisi, Kecepatan, Format) dan klip terpilih (Belah, Kecepatan, Animasi, Volume, Hapus). Pindah tingkat dengan animasi 200ms; tombol "Kembali" ada di tingkat kedua.
- ukuran min 64x72dp; ikon 24 + label `xs` satu baris. state: default, terpilih (`accent`), disabled (redup), terkunci Pro (lencana).
- token: latar `surface`; teks `text`; terpilih `accent`.
- a11y: satu elemen untuk ikon + label (dibaca "Teks, tombol"); terkunci dibaca "Fitur Pro"; urutan fokus kiri ke kanan; gulir horizontal memberi petunjuk item terpotong di tepi.
- ikon kandidat: ContentCut, TextFields, MusicNote, AutoAwesome, Tune, Speed, Delete, AspectRatio.
- dipakai: S03, S04.

**Preview canvas**
- menampilkan rasio proyek dengan letterbox di `bg`. gestur: seret satu jari = pindah item terpilih; cubit dua jari = skala dan putar; ketuk = pilih; ketuk kosong = batal pilih.
- state: kosong, memuat, memutar, jeda, item terpilih (bingkai 2dp `accent` dengan 4 handle sudut 24dp, area sentuh 48dp), error decode (pesan + tombol coba lagi).
- a11y: ada tombol setara untuk pindah/skala (panel Transform) bagi pengguna yang tidak bisa bergestur.
- dipakai: S03, S07, S18.

**Transport row**
- tombol putar/jeda 48dp, timecode `mm:ss.mmm / total` pakai `TimecodeStyle` (angka rata), undo/redo di kanan.
- state: memutar, jeda, di ujung (putar = ulang dari awal). dipakai: S03.

**Timeline** (inti produk; dibangun di M2)
- penggaris waktu (24dp) di atas; track video utama 56dp berisi thumbnail; track overlay, teks, audio masing-masing 36dp. Playhead tetap di tengah, isi timeline bergeser (waktu = posisi gulir ÷ skala).
- skala awal 80dp per detik; rentang zoom 20 sampai 400dp per detik (nilai awal, disetel saat uji). Cubit = zoom; seret = gulir; tahan-lalu-seret klip = ubah urutan.
- warna track: `track-video`, `track-overlay`, `track-text`, `track-audio`; setiap track juga punya ikon kecil + label kiri (bukan warna saja).
- state: proyek kosong ("Tambah klip" di ujung), klip terpilih (garis `accent` 2dp), memuat thumbnail (blok `surface-raised`), zoom min/maks, drag-reorder (klip terangkat, sisanya bergeser), snap ke tepi klip dan playhead (getaran ringan).
- a11y: tiap klip: "Klip 2 dari 5, durasi 4 detik"; aksi kustom TalkBack: "Belah di playhead", "Hapus", "Pindah ke kiri", "Pindah ke kanan"; tombol geser playhead ±1 frame dan ±1 detik.
- dipakai: S03.

**Playhead**
- garis `playhead` (putih) lebar 2dp setinggi timeline, kepala 12dp di atas. Tidak bisa diseret sendiri (timeline yang bergeser); kontras ≥9:1 pada semua warna track.

**Klip + handle trim**
- blok dengan radius `sm`, thumbnail, durasi di sudut kanan bawah (teks `xs` di latar `bg` 60%). Saat terpilih muncul dua handle 16dp (tampak) dengan area sentuh 48dp, garis `accent`.
- state: normal, terpilih, sedang di-trim (tampil durasi baru), terlalu pendek (min 100 ms; handle berhenti, getar), media hilang (ikon peringatan + "Media tidak ditemukan", ketuk untuk pilih ulang).
- a11y: trim juga bisa lewat tombol "Awal +/-1 frame" dan "Akhir +/-1 frame" di toolbar klip.

**Bottom sheet panel** (Teks, Audio, Efek, Filter, Transisi, Animasi, Format, Kecepatan)
- tinggi 40% layar (bisa ditarik ke 70%); sudut atas radius `lg`; latar `surface`; pegangan 32x4dp di atas; judul `lg`.
- state: tertutup, terbuka sebagian, terbuka penuh, sedang memuat isi. Timeline dan preview tetap terlihat di atas sheet.
- a11y: fokus pindah ke judul sheet saat dibuka, tombol "Tutup" 48dp, gestur tarik punya tombol setara.
- dipakai: S05–S18.

**Tile aset (grid)** (efek, transisi, animasi, stiker, filter)
- grid 3 kolom (tile min 96dp, kotak), jarak 8dp, radius `md`, latar `surface-raised`, nama di bawah (`xs`). Tombol + 32dp di pojok untuk menambah; ketuk tile = pratinjau.
- state: normal, terpilih (garis `accent`), terkunci (lencana PRO), memuat, error ("Gagal memuat, ketuk untuk ulang").
- a11y: "Efek Kilau, tombol, ketuk dua kali untuk pratinjau"; aksi kustom "Tambahkan ke klip".
- dipakai: S06, S13, S14, S15, S16.

**Slider** (kecepatan, volume, intensitas, ukuran teks)
- trek 4dp, jempol 20dp (area sentuh 48dp), label nilai di atas jempol saat digeser; tombol -/+ di ujung.
- state: default, ditarik, disabled. a11y: nilai dibaca ("Volume 80 persen"); langkah 1 lewat tombol -/+.
- dipakai: S05, S07, S14.

**SegmentedTabs** (kode: `SegmentedTabs`)
- pil horizontal; terpilih = latar `surface-raised` + teks `accent` + tebal. tinggi min 48dp.
- a11y: peran Tab, grup selectable. dipakai: S06, S09.

**ProBadge** (kode: `ProBadge`)
- pil `premium` dengan teks "PRO" `on-premium`. Menandai aset/opsi berbayar; tidak pernah memblokir diam-diam: ketuk membuka S21 dengan penjelasan.
- dipakai: S10, S13, S15, S19. (Aktif hanya setelah fitur langganan, fase M6.)

**Dialog progres**
- modal tengah `surface-raised`, radius `lg`; judul, bar progres 4dp, persen, tombol "Batal" (ghost). Ekspor menambahkan baris "Jangan keluar dari aplikasi" selama belum memakai layanan latar.
- state: berjalan, selesai (tombol Bagikan + Selesai), gagal (kode kesalahan singkat + Coba lagi), dibatalkan.
- a11y: kemajuan diumumkan tiap 10% (live region), tidak tiap persen.
- dipakai: S08, S20.

**Dialog konfirmasi / izin**
- judul + satu kalimat penjelasan + dua tombol (utama kanan). Untuk izin: jelaskan kenapa sebelum dialog sistem muncul.
- state: normal, setelah ditolak ("Buka pengaturan"). dipakai: S02, S11.

**Kolom teks** (isi teks, nama proyek)
- tinggi min 48dp, garis `border-input`, label di atas, radius `md`. state: default, fokus (garis 2dp `accent`), error (garis `danger` + pesan + ikon), disabled.
- dipakai: S07, rename proyek di S01.

**Pemilih warna teks**
- baris swatch 32dp (area sentuh 48dp), 12 warna siap pakai + "Kustom". Terpilih = cincin `accent` + tanda centang (bukan warna saja). a11y: tiap swatch punya nama warna ("Merah", "Biru muda").
- dipakai: S07.

**Kartu proyek** (S01)
- grid 2 kolom; thumbnail 9:16 (radius `md`), nama, tanggal ubah, durasi. Menu ⋮: Ganti nama, Duplikat, Hapus (dengan dialog konfirmasi).
- state: normal, media hilang (lencana peringatan), menyimpan. a11y: "Proyek Liburan, 1 menit 5 detik, diubah kemarin".

**Empty state** (S01 kosong, timeline kosong, panel kosong)
- ikon 48dp `text-muted`, judul `lg`, satu kalimat, satu tombol aksi. Ilustrasi sengaja tidak ada; kalau nanti dibuat, harus orisinal.

**Snackbar**
- bawah layar di atas toolbar; satu baris + satu aksi (mis. "Urungkan"); hilang 4 detik; dibaca TalkBack.

## Teks antarmuka (draf, ditulis baru)

| tempat | teks |
| --- | --- |
| toolbar utama | Potong, Teks, Audio, Efek, Filter, Transisi, Kecepatan, Format |
| toolbar klip | Belah, Kecepatan, Animasi, Volume, Hapus, Kembali |
| S01 kosong | "Belum ada proyek." / "Pilih video dari galeri untuk mulai menyunting." / Mulai proyek |
| S02 izin ditolak | "Aplikasi tidak bisa membaca galeri." / "Izinkan akses agar Anda bisa memilih video." / Buka pengaturan |
| S08 tak ada ucapan | "Tidak ada ucapan terdeteksi di klip ini." |
| S11 mikrofon | "Untuk merekam suara, izinkan akses mikrofon." |
| S19 ekspor | Resolusi, Kecepatan frame, Ekspor |
| S20 selesai | "Video tersimpan di galeri." / Bagikan / Selesai |
| S20 gagal | "Ekspor gagal. Coba lagi atau turunkan resolusi." |
| media hilang | "Media tidak ditemukan. Pilih ulang file ini." |
| Pro | "Fitur Pro" |

## Pembaruan M3 (2026-12-07)
- **`TextSwatches` (12 warna preset di `tokens.json` -> `Tokens.kt`):** Putih, Hitam, Merah, Oranye, Kuning, Hijau, Toska, Biru muda, Biru, Ungu, Merah muda, Krem. Komponen `ColorSwatchPicker` memakai token `TextSwatches.all` tanpa nilai hex mentah.
- **`LabeledSliderRow`:** Slider dengan tombol `-` dan `+` (48dp) untuk ukuran teks (12–64sp), durasi teks, dan volume klip/audio (0%–200%).
- **`TrackHeaderBadge`:** Penanda track kiri (`Video`, `Teks`, `Audio`) yang menggabungkan ikon + label + warna token (`trackVideo`, `trackText`, `trackAudio`).
- **Kontras:** `contrast.py` dijalankan ulang pada `tokens.json` -> 36 pasangan, 0 gagal AA.

## Pembaruan M4 (2026-12-07)
- **`PresetGridPicker`:** Grid pilihan orisinal untuk efek, filter, transisi, animasi, dan stiker (`Sizes.tileMin = 88dp`, `Tokens.accent`, `Tokens.surfaceRaised`, tanpa hex mentah).
- **`SpeedCurveEditor`:** Grafik kurva kecepatan interaktif (`0.1x–10x`) dengan garis referensi `1.0x` dan titik seret.
- **`TransformControlsPanel`:** Slider + tombol `-`/`+` aksesibel untuk skala, rotasi, dan opasitas overlay/stiker.

## Pembaruan M5 (2026-12-07)
- **`MicLevelMeter`:** Indikator level mikrofon real-time memakai token `success`, `warning`, dan `danger`.
- **`ModelDownloadProgressCard`:** Kartu unduhan model Whisper on-device (progres, resume, batal, pesan privasi).
- **`KeyframeTrackBar`:** Bilah penanda keyframe belah ketupat (`Sizes.keyframeDiamond = 12dp`).
- **`FontListPicker`:** Daftar font bawaan + font lokal `.ttf`/`.otf` + tombol Impor font.

## Pembaruan M6 (2026-12-07)
- **`ChromaSwatches` & `ChromaColorPicker`:** Pilihan warna kunci chroma (`Hijau layar`, `Biru layar`, `Sian`, `Magenta`, `Putih`, `Hitam`) dari `tokens.json` tanpa hex mentah.
- **`CompareBeforeAfterToggle`:** Tombol bandingkan `Sesudah` vs `Sebelum (Asli)` untuk reduksi bising audio dan efek visual.
