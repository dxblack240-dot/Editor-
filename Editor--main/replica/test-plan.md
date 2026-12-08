# Test plan (aplikasi Android, M2)

Status: DITULIS, BELUM DIJALANKAN. Tidak ada perangkat/SDK di sesi ini. Kolom "otomatis" = tes unit di
`app/src/test` (jalan di GitHub Actions). Sisanya manual di HP. Tes hanya pada klon, bukan aplikasi asli.

| ID | flow | langkah / kasus | harus terjadi | otomatis |
| --- | --- | --- | --- | --- |
| F01-H1 | F01 | Beranda > Mulai proyek > pilih video > Ekspor > Ekspor | Video MP4 muncul di galeri (Movies/Editor), bisa diputar | manual |
| F01-H2 | F01 | Tutup app (swipe), buka lagi | Proyek masih ada dan terbuka | manual |
| F01-E1 | F01 | Batal di pemilih media | Tetap di beranda, tanpa error | manual |
| F01-E2 | F01 | Pilih file video rusak | Pesan "tidak bisa dibaca" | manual |
| F01-E3 | F01 | Tutup app saat ekspor | Tidak ada file setengah jadi di galeri | manual |
| F01-E4 | F01 | Tekan Ekspor dua kali cepat | Hanya satu ekspor, satu file | manual |
| F01-E5 | F01 | Putar layar/ganti mode gelap saat ekspor | Ekspor tidak ulang/mati | manual |
| F01-N1 | F01 | Storage hampir penuh | Pesan gagal, tak crash | manual |
| F01-N2 | F01 | Video asli dihapus dari galeri lalu buka proyek | Pesan error, tak crash | manual |
| F02-H1 | F02 | Geser playhead, Belah | Dua klip; total durasi sama | unit |
| F02-H2 | F02 | Pilih klip, Hapus | Klip hilang; Urungkan mengembalikan | unit |
| F02-H3 | F02 | Pilih klip, Ke kiri/kanan | Urutan berubah; ekspor mengikuti | unit + manual |
| F02-H4 | F02 | Pilih klip, geser RangeSlider | Durasi baru; preview terpotong | unit + manual |
| F02-E1 | F02 | Belah <100 ms dari tepi | Tidak berbuat apa-apa | unit |
| F02-E2 | F02 | Trim sampai durasi minimum | Berhenti di 100 ms | unit |
| F02-E3 | F02 | Hapus klip terakhir | Layar "Timeline kosong" + Tambah klip | manual |
| F02-E4 | F02 | Tambah klip dari video beda rasio/rotasi | Preview dan ekspor benar | manual |
| F02-E5 | F02 | Putar sampai habis lalu Putar lagi | Mulai dari awal | manual |
| F02-E6 | F02 | Geser timeline saat memutar | Pemutaran berhenti, posisi mengikuti | manual |
| F06-H1 | F06 | Ganti rasio 16:9 lalu ekspor | Video 16:9 (bilah hitam bila perlu) | manual |
| A11y-1 | semua | TalkBack: baca klip, tombol toolbar | "Klip 2 dari 3, durasi 4 detik"; tombol berlabel | manual |
| A11y-2 | semua | Font 200%, layar 360dp | Tak ada teks terpotong parah | manual |

## Kasus Uji M3 (2026-12-07)

| ID | flow | langkah / kasus | harus terjadi | otomatis |
| --- | --- | --- | --- | --- |
| F01-H3 | F01 | Pilih multi video + foto di Pemilih media | Semua media terbaca masuk timeline; foto berdurasi default 3 dtk | manual |
| F02-H5 | F02 | Tap klip -> seret handle trim kiri/kanan di tepi klip | Durasi klip berubah dan tersimpan ke UndoStack | unit + manual |
| F02-H6 | F02 | Cubit dua jari di timeline / tekan Zoom +/- | Skala penggaris (20–400 dp/dtk) & lebar klip berubah mulus | manual |
| F03-H1 | F03 | Teks > Tambah teks -> isi teks, pilih font/warna/ukuran | Teks tampil di preview & muncul di track teks | unit + manual |
| F03-H2 | F03 | Seret teks di preview canvas | Posisi (posX, posY) berpindah & bisa di-undo/redo | unit + manual |
| F03-H3 | F03 | Ubah mulai & durasi teks di S07 -> Ekspor | Teks muncul hanya pada rentang waktu tersebut di MP4 | manual |
| F03-E1 | F03 | Hapus semua karakter di input teks | Error "Isi teks tidak boleh kosong"; tombol Selesai nonaktif | unit + manual |
| F03-E2 | F03 | Isi teks panjang (60+ karakter) di layar sempit | Teks terbungkus rapi, panel bisa digulir tanpa terpotong | manual |
| F04-H1 | F04 | Audio > Musik lokal -> pilih MP3/M4A | Item audio muncul di track audio & terdengar saat diputar | unit + manual |
| F04-H2 | F04 | Pilih klip video -> Audio > Ekstrak | File .m4a terekstrak masuk track audio | manual |
| F04-H3 | F04 | Audio > Volume -> ubah volume klip & audio | Perubahan volume terdengar di preview dan hasil ekspor | unit + manual |
| F04-E1 | F04 | Ekstrak audio dari klip foto atau video tanpa audio | Pesan error jelas, aplikasi tidak crash | manual |
| DB-M1 | semua | Upgrade app dari DB v1 (M2) ke v2 (M3) | Proyek dan klip M2 tetap utuh setelah migrasi | manual |

## Kasus Uji M4 (2026-12-07)

| ID | flow | langkah / kasus | harus terjadi | otomatis |
| --- | --- | --- | --- | --- |
| F05-H1 | F05 | Kecepatan konstan 0.1x / 2x / 100x | Durasi klip & penggaris timeline menyesuaikan otomatis | unit + manual |
| F05-H2 | F05 | Kurva kecepatan: pilih preset & seret titik | Grafik & durasi rata-rata berubah; bisa di-undo | unit + manual |
| F05-H3 | F05 | Freeze frame di tengah & di ujung klip | Klip beku 3 dtk disisipkan tanpa crash | unit + manual |
| F05-H4 | F05 | Filter warna (11 preset) & Adjust (6 slider) | Preview & hasil ekspor menampilkan warna identik | manual |
| F05-H5 | F05 | Efek visual (8 preset) & Animasi Masuk/Keluar/Kombo | Preset tersimpan di `clip_effects`; intensitas/durasi berubah | unit + manual |
| F05-H6 | F05 | Transisi antar dua klip | Ikon sambung berubah aksen; durasi dibatasi klip terpendek | unit + manual |
| F05-H7 | F05 | Track Overlay & Stiker (geser/cubit/putar) | Overlay & stiker tampil di preview pada rentang waktunya | unit + manual |
| F05-E1 | F05 | Reverse pada klip foto vs video >30 dtk | Nonaktif di foto; peringatan performa di video panjang | unit + manual |
| F05-E2 | F05 | Overlay dimulai mendekati akhir video utama | Tidak mengubah `totalDurationMs` utama, tidak crash | unit + manual |
| DB-M2 | semua | Upgrade DB v2 -> v3 (`MIGRATION_2_3`) | Proyek, klip, teks, audio M3 tetap utuh; tabel `clip_effects` dibuat | manual |

## Kasus Uji M5 (2026-12-07)

| ID | flow | langkah / kasus | harus terjadi | otomatis |
| --- | --- | --- | --- | --- |
| F03-H4 | F03 | Teks otomatis (arm64-v8a): unduh model -> Buat | Progres unduh & proses per 30 detik tampil; item teks muncul | manual |
| F03-H5 | F03 | Edit caption: ubah teks, geser waktu, Belah/Gabung baris | Baris terbelah/tergabung dengan durasi tepat | unit + manual |
| F03-H6 | F03 | Pilih Template gaya teks & Impor font `.ttf`/`.otf` | Tampilan teks berubah & font ikut saat ekspor | unit + manual |
| F03-E3 | F03 | Auto captions offline / ruang <200MB / bukan arm64 / file font rusak | Pesan error jelas, tidak crash, unduhan bisa dilanjutkan | manual |
| F03-ID1 | F03 | **Uji manual 3 sampel suara Indonesia** (1) jelas di ruangan tenang, (2) berisik latar musik/jalan, (3) campur bahasa Inggris | Catat akurasi kata (WER perkiraan) dan waktu proses per 1 menit audio di HP Anda | manual |
| F04-H4 | F04 | Voiceover: izinkan mikrofon -> Rekam -> Stop & Simpan | Level meter bergerak; file `.m4a` masuk track audio | manual |
| F04-H5 | F04 | TTS bawaan Android: pilih teks & bahasa -> Terapkan | File `.wav` masuk track audio tanpa suara berlisensi | manual |
| F04-H6 | F04 | Atur Fade in & Fade out audio -> Ekspor | Volume naik/turun mulus di awal/akhir audio | unit + manual |
| F04-E2 | F04 | Tolak izin mikrofon / bahasa TTS belum terpasang | Tombol "Buka pengaturan" atau pesan bahasa jelas | manual |
| F05-H8 | F05 | Keyframe: tambah 2 titik (Linear / Ease In) -> cek nilai | Interpolasi sesuai kurva di preview | unit + manual |
| F06-H2 | F06 | Ekspor 4K (bila didukung) / pilih fps / bitrate / toggle watermark | Hanya opsi didukung encoder tampil; watermark default mati | manual |
| DB-M3 | semua | Upgrade DB v3 -> v4 (`MIGRATION_3_4`) | Data M2–M4 utuh; tabel `keyframes` & `user_fonts` dibuat | manual |

## Kasus Uji M6 (2026-12-07)

| ID | flow | langkah / kasus | harus terjadi | otomatis |
| --- | --- | --- | --- | --- |
| F08-H1 | F08 | Chroma Key: pilih warna hijau, atur toleransi & kehalusan | Latar hijau tersisih di preview & ekspor | manual |
| F08-H2 | F08 | Cutout Orang: aktifkan pada klip orang & nyalakan mode ringan | Status aktif tersimpan; mode preview ringan mengurangi beban GPU | manual |
| F08-H3 | F08 | Reduksi Bising: aktifkan lalu tekan Bandingkan Sebelum/Sesudah | Perbedaan desis terdengar saat ekspor/preview | manual |
| F08-H4 | F08 | Auto Cut: deteksi jeda ucapan & ketukan -> Terapkan / Batalkan | Klip terbelah sesuai titik usulan; Batalkan tidak mengubah proyek | unit + manual |
| F08-H5 | F08 | Pelacakan Objek: pilih teks/stiker -> Mulai lacak | Keyframe `POS_X`/`POS_Y` terbuat di proyek | manual |
| F08-H6 | F08 | Template Berslot: pilih 1 dari 3 template buatan sendiri -> Terapkan | Klip & teks tersusun sesuai slot; bisa di-undo | unit + manual |
| F08-E1 | F08 | Stabilisasi pada klip >30 detik | Peringatan tampil dan sakelar stabilisasi dinonaktifkan | manual |
| F08-HP1 | F08 | **Uji performa HP menengah:** ukur FPS preview, waktu ekspor, dan panas HP per efek berat | Catat angka FPS, durasi ekspor, dan suhu terasa | manual |
| F08-HP2 | F08 | **Uji kualitas Cutout pada 3 klip:** (1) terang, (2) gelap, (3) banyak orang | Catat ketajaman tepi & artefak per kondisi cahaya | manual |
| F06-H3 | F06 | Ekspor HDR (bila didukung) / fallback SDR | Tidak ada watermark; perangkat non-HDR otomatis pakai SDR | manual |
| DB-M4 | semua | Upgrade DB v4 -> v5 (`MIGRATION_4_5`) | Data proyek M2–M5 tetap utuh | manual |
